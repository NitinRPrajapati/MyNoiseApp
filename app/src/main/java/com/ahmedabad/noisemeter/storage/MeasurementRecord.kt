package com.ahmedabad.noisemeter.storage

import com.ahmedabad.noisemeter.acoustics.NoiseIndices
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.Quality
import com.ahmedabad.noisemeter.assessment.assessQuality
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.measurement.RecordedSample
import java.time.ZoneId

/**
 * A finished measurement with everything needed to write its files.
 *
 * @property samples at least one, with calibration already applied.
 * @property bands the bands of every sample's bandLeqDb, in the same order.
 * @property calibration null if the levels are uncalibrated estimates.
 * @property heightM phone height above ground, as entered by the user.
 * @property area null if the user did not choose one.
 * @property device phone and sensor descriptions, as name to value.
 */
class MeasurementRecord(
    val samples: List<RecordedSample>,
    val bands: List<ThirdOctaveBand>,
    val mode: SamplingMode,
    val inputPath: InputPath,
    val calibration: Calibration?,
    val heightM: Double,
    val startedMillis: Long,
    val area: AreaType?,
    val device: List<Pair<String, String>>,
    val zone: ZoneId = ZoneId.systemDefault(),
) {
    val results: NoiseIndices = NoiseIndices.of(DoubleArray(samples.size) { samples[it].level.laeqDb })

    /** The period of most of the measurement, if it runs from day into night or back. */
    val period: LimitPeriod = LimitPeriod.at(samples[samples.size / 2].tag.epochMillis, zone)

    fun withArea(area: AreaType) = MeasurementRecord(
        samples, bands, mode, inputPath, calibration, heightM, startedMillis, area, device, zone,
    )

    /** Time actually measured, without pauses. */
    val durationMillis: Long get() = samples.size.toLong() * mode.durationMillis

    val quality: Quality = assessQuality(samples.map { it.tag }, durationMillis, calibration)

    /** Mean over the samples whose speed is known; null if there are none. */
    val averageSpeedMps: Double?
        get() = samples.mapNotNull { it.tag.fix?.speedMps?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
}
