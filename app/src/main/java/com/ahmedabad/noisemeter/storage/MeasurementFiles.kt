package com.ahmedabad.noisemeter.storage

import com.ahmedabad.noisemeter.assessment.differenceFromLimit
import com.ahmedabad.noisemeter.assessment.healthRisks
import com.ahmedabad.noisemeter.assessment.ncClass
import com.ahmedabad.noisemeter.assessment.neiClass
import com.ahmedabad.noisemeter.assessment.nplClass
import com.ahmedabad.noisemeter.assessment.tniClass
import com.ahmedabad.noisemeter.assessment.noiseExposureIndex
import com.ahmedabad.noisemeter.measurement.RecordedSample
import com.ahmedabad.noisemeter.ui.LevelClass
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

// Names read back by MeasurementStore when listing saved measurements.
internal const val STARTED_UTC = "started_utc"
internal const val DURATION_S = "duration_s"
internal const val LAEQ_DB = "laeq_db"
internal const val AREA_TYPE = "area_type"
internal const val QUALITY_SCORE = "quality_score"
internal const val ABOVE_LIMIT_DB = "above_cpcb_limit_db"

private val UTC_TIME =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).withZone(ZoneOffset.UTC)

/** One exported field. [value] returns a number, Boolean or text, or null where it was unknown. */
private class Field(val name: String, val value: (index: Int, sample: RecordedSample) -> Any?)

/** A number with a fixed count of decimals, always with a decimal point whatever the phone's language. */
private class Fixed(val value: Double, val decimals: Int) {
    override fun toString(): String = String.format(Locale.ROOT, "%.${decimals}f", value)
}

private fun Number.fixed(decimals: Int) = Fixed(toDouble(), decimals)

/** The per-sample fields, shared by both formats. [options] can only leave fields out. */
private fun MeasurementRecord.fields(options: ExportOptions): List<Field> {
    // A colon before the milliseconds, as specified. It also stops Excel from shortening the time.
    val localTime = DateTimeFormatter.ofPattern("HH:mm:ss:SSS", Locale.ROOT).withZone(zone)
    val height = heightM.fixed(2)
    return listOfNotNull(
        Field("sample") { i, _ -> i + 1 },
        Field("time_utc") { _, s -> utc(s.tag.epochMillis) }.takeIf { options.timestamps != TimestampFormat.LOCAL },
        Field("time_local") { _, s -> localTime.format(Instant.ofEpochMilli(s.tag.epochMillis)) }
            .takeIf { options.timestamps != TimestampFormat.UTC },
        Field(LAEQ_DB) { _, s -> s.level.laeqDb.fixed(1) },
        Field("x_longitude") { _, s -> s.tag.fix?.longitude?.fixed(7) },
        Field("y_latitude") { _, s -> s.tag.fix?.latitude?.fixed(7) },
        Field("gps_accuracy_m") { _, s -> s.tag.fix?.accuracyM?.fixed(1) },
        Field("height_above_ground_m") { _, _ -> height },
        Field("gps_altitude_m") { _, s -> s.tag.fix?.altitudeM?.fixed(1) },
        Field("bearing_deg") { _, s -> s.tag.headingDeg },
        Field("held_correctly") { _, s -> s.tag.heldCorrectly },
        Field("speed_mps") { _, s -> s.tag.fix?.speedMps?.fixed(2) },
        Field("high_speed") { _, s -> s.tag.fix?.takeIf { it.speedMps != null }?.isHighSpeed }.takeIf { options.tagHighSpeed },
    ) + bands.mapIndexed { index, band ->
        val hz = band.nominalHz.toString().removeSuffix(".0")
        Field("leq_${hz}hz_db") { _, s -> s.level.bandLeqDb[index].fixed(1) }
    }
}

/** One row per sample, with empty cells for unknown values. */
fun MeasurementRecord.writeCsv(out: Appendable, options: ExportOptions = ExportOptions()) {
    val fields = fields(options)
    out.appendCsvRow(fields.map { it.name })
    samples.forEachIndexed { i, sample -> out.appendCsvRow(fields.map { it.value(i, sample) }) }
}

/** One feature per sample (RFC 7946). Samples without a GPS fix are kept, with a null geometry. */
fun MeasurementRecord.writeGeoJson(out: Appendable, options: ExportOptions = ExportOptions()) {
    val fields = fields(options)
    out.append("{\"type\":\"FeatureCollection\",\"features\":[")
    samples.forEachIndexed { i, sample ->
        out.append(if (i == 0) "\n" else ",\n").append("{\"type\":\"Feature\",\"geometry\":")
        val fix = sample.tag.fix
        if (fix == null) {
            out.append("null")
        } else {
            val position = listOfNotNull(fix.longitude.fixed(7), fix.latitude.fixed(7), fix.altitudeM?.fixed(1))
            out.append("{\"type\":\"Point\",\"coordinates\":").append(position.joinToString(",", "[", "]")).append("}")
        }
        out.append(",\"properties\":{")
        fields.forEachIndexed { f, field ->
            if (f > 0) out.append(',')
            // The only text values are times formatted above, so nothing needs escaping.
            val value = field.value(i, sample)
            out.append("\"${field.name}\":").append(if (value is String) "\"$value\"" else value.toString())
        }
        out.append("}}")
    }
    out.append("\n]}\n")
}

/** Session details as field,value rows. */
fun MeasurementRecord.writeInfo(out: Appendable, options: ExportOptions = ExportOptions()) {
    val limitDb = area?.limitDb(period)
    val levels = DoubleArray(samples.size) { samples[it].level.laeqDb }
    val repartition = LevelClass.repartition(levels, mode.durationMillis)
    val seconds = repartition?.values?.sum()
    val rows = listOfNotNull<Pair<String, Any?>>(
        "field" to "value",
        STARTED_UTC to utc(startedMillis),
        "ended_utc" to utc(samples.last().tag.epochMillis),
        "time_zone" to zone.id,
        DURATION_S to (durationMillis / 1000.0).fixed(3),
        "sampling_interval_s" to (mode.durationMillis / 1000.0).fixed(3),
        "samples" to samples.size,
        "samples_without_gps" to samples.count { it.tag.fix == null },
        ("samples_high_speed" to samples.count { it.tag.fix?.isHighSpeed == true }).takeIf { options.tagHighSpeed },
        "average_speed_mps" to averageSpeedMps?.fixed(2),
        "height_above_ground_m" to heightM.fixed(2),
        LAEQ_DB to results.laeq.fixed(1),
        "minimum_laeq_db" to results.min.fixed(1),
        "maximum_laeq_db" to results.max.fixed(1),
        "l10_db" to results.l10.fixed(1),
        "l50_db" to results.l50.fixed(1),
        "l90_db" to results.l90.fixed(1),
        "noise_climate_db" to results.noiseClimate.fixed(1),
        "noise_pollution_level_db" to results.noisePollutionLevel.fixed(1),
        "traffic_noise_index_db" to results.trafficNoiseIndex.fixed(1),
        AREA_TYPE to area?.name,
        "cpcb_period" to period.name,
        "cpcb_limit_db" to limitDb,
        ABOVE_LIMIT_DB to limitDb?.let { differenceFromLimit(results.laeq, it).fixed(1) },
        "noise_exposure_index" to limitDb?.let { noiseExposureIndex(results.laeq, it).fixed(3) },
        // RNE: the percentage of the one-second LAeq values in each level range, and how many there are.
        "rne_seconds" to seconds,
        *LevelClass.entries.map { levelClass ->
            "rne_${RNE_RANGES.getValue(levelClass)}_pct" to seconds?.let { 100.0 * repartition.getValue(levelClass) / it }?.fixed(1)
        }.toTypedArray(),
        // Interpretation classes (the app's own, not CPCB rules), as stable codes.
        "nc_class" to ncClass(results.noiseClimate).code,
        "tni_class" to tniClass(results.trafficNoiseIndex).code,
        "npl_class" to nplClass(results.noisePollutionLevel).code,
        "npl_annoyed" to nplClass(results.noisePollutionLevel).annoyedCode,
        "nei_class" to limitDb?.let { neiClass(results.laeq, it).code },
        "rne_class" to repartition?.let { LevelClass.interpretRepartition(it).code },
        "who_long_term_risks" to healthRisks(results.laeq, period).joinToString(" ").ifEmpty { "none" },
        QUALITY_SCORE to quality.score,
        "quality_findings" to quality.findings.joinToString(" "),
        "overall_level_weighting" to "A",
        "band_level_weighting" to "none",
        "calibrated" to (calibration != null),
        "calibration_method" to calibration?.method?.name,
        "calibration_gain_db" to calibration?.gainDb?.fixed(1),
        // One value per level, separated by spaces, in the order measured.
        "calibration_reference_db" to calibration?.points?.joinToString(" ") { it.referenceDb.fixed(1).toString() },
        "calibration_phone_db" to calibration?.points?.joinToString(" ") { it.deviceDb.fixed(1).toString() },
        "calibration_gain_spread_db" to calibration?.gainSpreadDb?.fixed(1),
        "calibration_linearity" to calibration?.linearity?.name,
        "calibration_utc" to calibration?.let { utc(it.epochMillis) },
        "audio_input" to inputPath.name,
    ) + if (options.deviceDetails) device else emptyList()
    for ((name, value) in rows) out.appendCsvRow(listOf(name, value))
}

/** The level ranges in RNE row names. */
private val RNE_RANGES = mapOf(
    LevelClass.QUIET to "under_45",
    LevelClass.MODERATE to "45_55",
    LevelClass.LOUD to "55_65",
    LevelClass.VERY_LOUD to "65_75",
    LevelClass.EXTREME to "75_plus",
)

private fun utc(epochMillis: Long): String = UTC_TIME.format(Instant.ofEpochMilli(epochMillis))

private fun Appendable.appendCsvRow(values: List<Any?>) {
    values.forEachIndexed { i, value ->
        if (i > 0) append(',')
        append(csvCell(value))
    }
    append("\r\n")
}

private fun csvCell(value: Any?): String {
    val text = value?.toString().orEmpty()
    return if (text.any { it in ",\"\r\n" }) "\"${text.replace("\"", "\"\"")}\"" else text
}
