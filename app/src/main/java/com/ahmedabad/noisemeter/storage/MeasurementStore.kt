package com.ahmedabad.noisemeter.storage

import android.content.Context
import com.ahmedabad.noisemeter.measurement.RecordedSample
import com.ahmedabad.noisemeter.settings.AppSettings
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A measurement on disk. The summary values are null if its info file cannot be read, or if it was
 * written by a version that did not record them.
 *
 * @property areaName an AreaType name.
 * @property aboveLimitDb positive above the CPCB limit, negative below.
 * @property place the middle of the walk; null without GPS.
 */
data class SavedMeasurement(
    val folder: File,
    val startedMillis: Long? = null,
    val durationMillis: Long? = null,
    val laeqDb: Double? = null,
    val areaName: String? = null,
    val qualityScore: Int? = null,
    val aboveLimitDb: Double? = null,
    val place: SavedPosition? = null,
) {
    val csv get() = File(folder, "${folder.name}.csv")
    val geoJson get() = File(folder, "${folder.name}.geojson")
    val info get() = File(folder, "${folder.name}_info.csv")
}

/**
 * Keeps each measurement in its own folder under [root], which is created when needed.
 *
 * @param exportOptions read at each save, so that the latest settings apply.
 */
class MeasurementStore(private val root: File, private val exportOptions: () -> ExportOptions = { ExportOptions() }) {
    /** The folder name must match res/xml: file_paths and the backup rules. */
    constructor(context: Context) : this(
        File(context.filesDir, "measurements"),
        { AppSettings.get(context).state.value.export },
    )

    /** The journal of a measurement that is about to start. Pass it to [save] afterwards. */
    fun openJournal(
        startedMillis: Long,
        samplesFrom: (Int) -> List<RecordedSample>,
        recordOf: (List<RecordedSample>) -> MeasurementRecord,
    ): MeasurementJournal {
        val file = File(root, JOURNAL_PREFIX + startedMillis)
        ownJournals += file.absolutePath
        return MeasurementJournal(file, samplesFrom, recordOf)
    }

    /**
     * Saves the measurements that were running when Android ended the app, and returns how many. Those
     * that cannot be saved now, for example because the storage is full, are kept for the next launch.
     */
    fun recover(): Deferred<Int> = saveScope.async {
        recovering.withLock {
            root.listFiles().orEmpty()
                .filter { it.name.startsWith(JOURNAL_PREFIX) && it.absolutePath !in ownJournals }
                .count(::recover)
        }
    }

    private fun recover(journal: File): Boolean {
        val record = try {
            readJournal(journal)
        } catch (_: IOException) {
            return false
        }
        // The app may have been ended after saving, just before the journal was deleted.
        val alreadySaved = record != null && File(root, nameOf(record)).isDirectory
        val saved = record != null && !alreadySaved && write(record)
        if (record == null || alreadySaved || saved) journal.delete()
        return saved
    }

    /**
     * Writes in the background, even if the caller goes away. The result is false if it failed; the
     * [journal] is then kept, so that [recover] can try again.
     */
    fun save(record: MeasurementRecord, journal: MeasurementJournal? = null): Deferred<Boolean> = saveScope.async {
        journal?.finish()
        write(record).also { saved -> if (saved) journal?.delete() }
    }

    private fun write(record: MeasurementRecord): Boolean {
        val name = nameOf(record)
        // Renamed once complete, so an interrupted save never looks like a measurement.
        val partial = File(root, PARTIAL_PREFIX + name)
        return try {
            partial.deleteRecursively()
            if (!partial.mkdirs()) throw IOException("Cannot create $partial")
            val options = exportOptions()
            File(partial, "$name.csv").bufferedWriter().use { record.writeCsv(it, options) }
            File(partial, "$name.geojson").bufferedWriter().use { record.writeGeoJson(it, options) }
            File(partial, "${name}_info.csv").bufferedWriter().use { record.writeInfo(it, options) }
            if (!partial.renameTo(File(root, name))) throw IOException("Cannot rename $partial")
            true
        } catch (_: IOException) {
            partial.deleteRecursively()
            false
        }
    }

    /** Rewrites the info file after a change. Does nothing if the measurement was deleted meanwhile. */
    fun updateInfo(record: MeasurementRecord): Deferred<Boolean> = saveScope.async {
        val saved = SavedMeasurement(File(root, nameOf(record)))
        if (!saved.folder.isDirectory) return@async true
        val partial = File(saved.folder, PARTIAL_PREFIX + saved.info.name)
        try {
            partial.bufferedWriter().use { record.writeInfo(it, exportOptions()) }
            Files.move(partial.toPath(), saved.info.toPath(), StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (_: IOException) {
            partial.delete()
            false
        }
    }

    /** Where [record] is, or will be, saved. */
    fun savedOf(record: MeasurementRecord) = SavedMeasurement(File(root, nameOf(record)))

    /** A saved measurement by its folder name, as given by [SavedMeasurement.folder]. */
    fun find(name: String): SavedMeasurement? =
        File(root, name).takeIf { '/' !in name && !name.startsWith(PARTIAL_PREFIX) && it.isDirectory }?.let(::readSummary)

    private fun nameOf(record: MeasurementRecord) =
        "noise_" + DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT)
            .withZone(record.zone)
            .format(Instant.ofEpochMilli(record.startedMillis))

    /** Newest first. Reads files, so do not call it on the main thread. */
    fun list(): List<SavedMeasurement> = root.listFiles().orEmpty()
        .filter { it.isDirectory && !it.name.startsWith(PARTIAL_PREFIX) }
        .sortedByDescending { it.name }
        .map(::readSummary)

    /** False if anything could not be removed. */
    fun delete(measurement: SavedMeasurement): Boolean = measurement.folder.deleteRecursively()

    private fun readSummary(folder: File): SavedMeasurement {
        val unread = SavedMeasurement(folder)
        val values = try {
            readInfo(unread.info.readLines())
        } catch (_: IOException) {
            return unread
        }
        return unread.copy(
            areaName = values[AREA_TYPE],
            qualityScore = values[QUALITY_SCORE]?.toIntOrNull(),
            aboveLimitDb = values[ABOVE_LIMIT_DB]?.toDoubleOrNull(),
            place = medianPosition(readSampleColumns(unread.csv.readLinesOrEmpty()).positions),
            startedMillis = values[STARTED_UTC]?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
            durationMillis = values[DURATION_S]?.toDoubleOrNull()?.let { (it * 1000).toLong() },
            laeqDb = values[LAEQ_DB]?.toDoubleOrNull(),
        )
    }

    private companion object {
        const val PARTIAL_PREFIX = "."
        const val JOURNAL_PREFIX = ".journal_"

        /** Journals made since the app was launched, whose measurements are still being looked after. */
        val ownJournals: MutableSet<String> = ConcurrentHashMap.newKeySet()
        val recovering = Mutex()
        val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
