package com.ahmedabad.noisemeter.storage

import java.io.File
import java.io.IOException

/** A WGS 84 position read back from a saved file. */
data class SavedPosition(val latitude: Double, val longitude: Double)

/**
 * Everything the Result page shows of a saved measurement, read back from its files. Files written by
 * older versions may lack rows; those values are simply absent from [info].
 *
 * @property info the _info.csv rows, name to value; empty cells are left out.
 * @property levels each sample's LAeq, in order.
 * @property positions each sample's position, where it had one.
 */
class SavedDetails(
    val measurement: SavedMeasurement,
    val info: Map<String, String>,
    val levels: DoubleArray,
    val positions: List<SavedPosition>,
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
        readSampleColumns(measurement.csv.readLines())
    } catch (_: IOException) {
        SampleColumns(DoubleArray(0), emptyList())
    }
    return SavedDetails(measurement, info, samples.levels, samples.positions)
}

/** The rows of an info file, without its header and without empty values. */
internal fun readInfo(lines: List<String>): Map<String, String> = lines.drop(1).mapNotNull { line ->
    val cells = parseCsvLine(line)
    val value = cells.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
    cells[0] to value
}.toMap()

internal class SampleColumns(val levels: DoubleArray, val positions: List<SavedPosition>)

/** The LAeq and position columns of a samples file, found by their names in the header. */
internal fun readSampleColumns(lines: List<String>): SampleColumns {
    if (lines.isEmpty()) return SampleColumns(DoubleArray(0), emptyList())
    val header = parseCsvLine(lines.first())
    val laeq = header.indexOf(LAEQ_DB)
    val x = header.indexOf("x_longitude")
    val y = header.indexOf("y_latitude")
    val levels = ArrayList<Double>(lines.size)
    val positions = ArrayList<SavedPosition>()
    for (line in lines.drop(1)) {
        if (line.isBlank()) continue
        val cells = parseCsvLine(line)
        cells.getOrNull(laeq)?.toDoubleOrNull()?.let(levels::add)
        val longitude = cells.getOrNull(x)?.toDoubleOrNull()
        val latitude = cells.getOrNull(y)?.toDoubleOrNull()
        if (longitude != null && latitude != null) positions += SavedPosition(latitude, longitude)
    }
    return SampleColumns(levels.toDoubleArray(), positions)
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
