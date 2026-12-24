package com.ahmedabad.noisemeter.storage

import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import java.io.File
import java.io.IOException

/** A WGS 84 position read back from a saved file. */
data class SavedPosition(val latitude: Double, val longitude: Double)

/** A sample's position with its LAeq, for the map. */
data class SavedPoint(val position: SavedPosition, val leqDb: Double)

/**
 * Everything the Result page shows of a saved measurement, read back from its files. Files written by
 * older versions may lack rows; those values are simply absent from [info].
 *
 * @property info the _info.csv rows, name to value; empty cells are left out.
 * @property levels each sample's LAeq, in order.
 * @property positions each sample's position, where it had one.
 * @property points the positions with their sample's LAeq, one per change of position.
 * @property bands the 1/3-octave bands of the samples file, in its column order.
 * @property bandLevels each sample's band levels, matching [levels]; empty if they cannot all be read.
 */
class SavedDetails(
    val measurement: SavedMeasurement,
    val info: Map<String, String>,
    val levels: DoubleArray,
    val positions: List<SavedPosition>,
    val points: List<SavedPoint> = emptyList(),
    val bands: List<ThirdOctaveBand> = emptyList(),
    val bandLevels: List<DoubleArray> = emptyList(),
) {
    fun number(name: String): Double? = info[name]?.toDoubleOrNull()

    /** The middle position of the walk, by the median of each coordinate; null without any GPS fix. */
    val place: SavedPosition? get() = medianPosition(positions)
}

/** Null if the info file cannot be read; the samples file is optional. Reads files: not on the main thread. */
fun readDetails(measurement: SavedMeasurement): SavedDetails? {
    val info = try {
        readInfo(measurement.info.readLines())
    } catch (_: IOException) {
        return null
    }
    val samples = try {
        readSampleColumns(measurement.csv.readLines(), withBands = true)
    } catch (_: IOException) {
        SampleColumns(DoubleArray(0), emptyList())
    }
    return SavedDetails(measurement, info, samples.levels, samples.positions, samples.points, samples.bands, samples.bandLevels)
}

/** The rows of an info file, without its header and without empty values. */
internal fun readInfo(lines: List<String>): Map<String, String> = lines.drop(1).mapNotNull { line ->
    val cells = parseCsvLine(line)
    val value = cells.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
    cells[0] to value
}.toMap()

internal class SampleColumns(
    val levels: DoubleArray,
    val positions: List<SavedPosition>,
    val points: List<SavedPoint> = emptyList(),
    val bands: List<ThirdOctaveBand> = emptyList(),
    val bandLevels: List<DoubleArray> = emptyList(),
)

/**
 * The LAeq and position columns of a samples file, found by their names in the header, and with
 * [withBands] its 1/3-octave band columns (`leq_<Hz>hz_db`). Rows without an LAeq are skipped.
 */
internal fun readSampleColumns(lines: List<String>, withBands: Boolean = false): SampleColumns {
    if (lines.isEmpty()) return SampleColumns(DoubleArray(0), emptyList())
    val header = parseCsvLine(lines.first())
    val laeq = header.indexOf(LAEQ_DB)
    val x = header.indexOf("x_longitude")
    val y = header.indexOf("y_latitude")
    val bandColumns = if (withBands) bandColumns(header) else emptyList()
    val levels = ArrayList<Double>(lines.size)
    val positions = ArrayList<SavedPosition>()
    val points = ArrayList<SavedPoint>()
    val bandLevels = ArrayList<DoubleArray>(if (withBands) lines.size else 0)
    var bandsReadable = bandColumns.isNotEmpty()
    for (line in lines.drop(1)) {
        if (line.isBlank()) continue
        val cells = parseCsvLine(line)
        val level = cells.getOrNull(laeq)?.toDoubleOrNull() ?: continue
        levels += level
        val longitude = cells.getOrNull(x)?.toDoubleOrNull()
        val latitude = cells.getOrNull(y)?.toDoubleOrNull()
        if (longitude != null && latitude != null) {
            val position = SavedPosition(latitude, longitude)
            positions += position
            if (withBands && points.lastOrNull()?.position != position) points += SavedPoint(position, level)
        }
        if (bandsReadable) {
            val row = DoubleArray(bandColumns.size) { cells.getOrNull(bandColumns[it].first)?.toDoubleOrNull() ?: Double.NaN }
            if (row.any { it.isNaN() }) bandsReadable = false else bandLevels += row
        }
    }
    return SampleColumns(
        levels.toDoubleArray(),
        positions,
        points,
        if (bandsReadable) bandColumns.map { it.second } else emptyList(),
        if (bandsReadable) bandLevels else emptyList(),
    )
}

/** Column index and band of each `leq_<Hz>hz_db` column, as `MeasurementFiles` names them. */
private fun bandColumns(header: List<String>): List<Pair<Int, ThirdOctaveBand>> = header.mapIndexedNotNull { index, name ->
    val hz = name.removePrefix("leq_").removeSuffix("hz_db").takeIf { name.startsWith("leq_") && name.endsWith("hz_db") }
    ThirdOctaveBand.ALL.find { it.nominalHz.toString().removeSuffix(".0") == hz }?.let { index to it }
}

internal fun medianPosition(positions: List<SavedPosition>): SavedPosition? {
    if (positions.isEmpty()) return null
    fun median(values: List<Double>) = values.sorted().let { it[it.size / 2] }
    return SavedPosition(median(positions.map { it.latitude }), median(positions.map { it.longitude }))
}

/** Splits one CSV row as the app writes it: commas, with double quotes around cells that need them. */
internal fun parseCsvLine(line: String): List<String> {
    val cells = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < line.length) {
        val c = line[i]
        when {
            quoted && c == '"' && line.getOrNull(i + 1) == '"' -> {
                cell.append('"')
                i++
            }
            c == '"' -> quoted = !quoted
            c == ',' && !quoted -> {
                cells += cell.toString()
                cell.clear()
            }
            else -> cell.append(c)
        }
        i++
    }
    cells += cell.toString()
    return cells
}

/** Reads [file] if it exists; for files that may be missing in old measurements. */
internal fun File.readLinesOrEmpty(): List<String> = try {
    readLines()
} catch (_: IOException) {
    emptyList()
}
