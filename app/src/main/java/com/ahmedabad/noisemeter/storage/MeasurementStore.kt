package com.ahmedabad.noisemeter.storage

import android.content.Context
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** A measurement on disk. The summary values are null if its info file cannot be read. */
data class SavedMeasurement(
    val folder: File,
    val startedMillis: Long? = null,
    val durationMillis: Long? = null,
    val laeqDb: Double? = null,
) {
    val csv get() = File(folder, "${folder.name}.csv")
    val geoJson get() = File(folder, "${folder.name}.geojson")
    val info get() = File(folder, "${folder.name}_info.csv")
}

/** Keeps each measurement in its own folder under [root], which is created when needed. */
class MeasurementStore(private val root: File) {
    /** The folder name must match res/xml: file_paths and the backup rules. */
    constructor(context: Context) : this(File(context.filesDir, "measurements"))

    /** Writes in the background, even if the caller goes away. The result is false if it failed. */
    fun save(record: MeasurementRecord): Deferred<Boolean> = saveScope.async {
        val name = nameOf(record)
        // Renamed once complete, so an interrupted save never looks like a measurement.
        val partial = File(root, PARTIAL_PREFIX + name)
        try {
            partial.deleteRecursively()
            if (!partial.mkdirs()) throw IOException("Cannot create $partial")
            File(partial, "$name.csv").bufferedWriter().use(record::writeCsv)
            File(partial, "$name.geojson").bufferedWriter().use(record::writeGeoJson)
            File(partial, "${name}_info.csv").bufferedWriter().use(record::writeInfo)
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
            partial.bufferedWriter().use(record::writeInfo)
            Files.move(partial.toPath(), saved.info.toPath(), StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (_: IOException) {
            partial.delete()
            false
        }
    }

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
            unread.info.readLines().associate { it.substringBefore(',') to it.substringAfter(',') }
        } catch (_: IOException) {
            return unread
        }
        return unread.copy(
            startedMillis = values[STARTED_UTC]?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
            durationMillis = values[DURATION_S]?.toDoubleOrNull()?.let { (it * 1000).toLong() },
            laeqDb = values[LAEQ_DB]?.toDoubleOrNull(),
        )
    }

    private companion object {
        const val PARTIAL_PREFIX = "."
        val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
