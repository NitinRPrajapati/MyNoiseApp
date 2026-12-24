package com.ahmedabad.noisemeter.results

import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.NcClass
import com.ahmedabad.noisemeter.assessment.NeiClass
import com.ahmedabad.noisemeter.assessment.NplClass
import com.ahmedabad.noisemeter.assessment.Quality
import com.ahmedabad.noisemeter.assessment.QualityFactor
import com.ahmedabad.noisemeter.assessment.QualityFinding
import com.ahmedabad.noisemeter.assessment.RneClass
import com.ahmedabad.noisemeter.assessment.TniClass
import com.ahmedabad.noisemeter.assessment.ncClass
import com.ahmedabad.noisemeter.assessment.neiClass
import com.ahmedabad.noisemeter.assessment.nplClass
import com.ahmedabad.noisemeter.assessment.tniClass
import com.ahmedabad.noisemeter.assessment.differenceFromLimit
import com.ahmedabad.noisemeter.assessment.noiseExposureIndex as neiOf
import com.ahmedabad.noisemeter.storage.MeasurementRecord
import com.ahmedabad.noisemeter.storage.SavedDetails
import com.ahmedabad.noisemeter.storage.SavedMeasurement
import com.ahmedabad.noisemeter.ui.LevelClass
import java.time.Instant

/**
 * What the Result page shows, from a measurement just finished or one read back from its files. Any
 * value an older file lacks is null and shown as unknown, never estimated.
 *
 * @property levels each sample's LAeq, in order.
 * @property samplingIntervalMillis the duration of each of [levels]; null if unknown.
 * @property saved where its files are; null until a new measurement has been saved.
 */
class ResultDetails(
    val startedMillis: Long?,
    val endedMillis: Long?,
    val durationMillis: Long?,
    val area: AreaType?,
    val period: LimitPeriod?,
    val laeqDb: Double?,
    val minDb: Double?,
    val maxDb: Double?,
    val l10Db: Double?,
    val l50Db: Double?,
    val l90Db: Double?,
    val noiseClimateDb: Double?,
    val noisePollutionLevelDb: Double?,
    val trafficNoiseIndexDb: Double?,
    val quality: Quality?,
    val levels: DoubleArray,
    val saved: SavedMeasurement?,
    val samplingIntervalMillis: Int?,
    private val savedScore: Int? = null,
) {
    /** The score, also from files whose findings this version cannot read. */
    val qualityScore: Int? get() = quality?.score ?: savedScore

    val limitDb: Int? get() = period?.let { area?.limitDb(it) }

    /** From LAeq rounded to 0.1 dB, so it agrees with the number on screen. */
    val differenceDb: Double? get() = laeqDb?.let { laeq -> limitDb?.let { differenceFromLimit(laeq, it) } }

    /** NEI = LAeq / CPCB limit; null without an area. */
    val noiseExposureIndex: Double? get() = laeqDb?.let { laeq -> limitDb?.let { neiOf(laeq, it) } }

    /**
     * Repartition of Noise Exposure: n_k, the number of one-second LAeq values in each level class k
     * (under 45 to over 75 dB(A)); RNE_k = n_k / N × 100. Null if the samples or their interval are unknown.
     */
    val repartition: Map<LevelClass, Int>? by lazy { LevelClass.repartition(levels, samplingIntervalMillis) }

    // Interpretation classes, from the values as calculated (from a saved file, as stored there).
    val ncInterpretation: NcClass? get() = noiseClimateDb?.let { ncClass(it) }
    val nplInterpretation: NplClass? get() = noisePollutionLevelDb?.let { nplClass(it) }
    val tniInterpretation: TniClass? get() = trafficNoiseIndexDb?.let { tniClass(it) }
    val neiInterpretation: NeiClass? get() = laeqDb?.let { laeq -> limitDb?.let { neiClass(laeq, it) } }
    val rneInterpretation: RneClass? get() = repartition?.let { LevelClass.interpretRepartition(it) }

    companion object {
        fun of(record: MeasurementRecord, saved: SavedMeasurement?): ResultDetails {
            val results = record.results
            return ResultDetails(
                startedMillis = record.startedMillis,
                endedMillis = record.samples.last().tag.epochMillis,
                durationMillis = record.durationMillis,
                area = record.area,
                period = record.period,
                laeqDb = results.laeq,
                minDb = results.min,
                maxDb = results.max,
                l10Db = results.l10,
                l50Db = results.l50,
                l90Db = results.l90,
                noiseClimateDb = results.noiseClimate,
                noisePollutionLevelDb = results.noisePollutionLevel,
                trafficNoiseIndexDb = results.trafficNoiseIndex,
                quality = record.quality,
                levels = DoubleArray(record.samples.size) { record.samples[it].level.laeqDb },
                saved = saved,
                samplingIntervalMillis = record.mode.durationMillis,
            )
        }

        fun of(details: SavedDetails): ResultDetails = ResultDetails(
            startedMillis = details.info["started_utc"]?.let(::parseInstant),
            endedMillis = details.info["ended_utc"]?.let(::parseInstant),
            durationMillis = details.number("duration_s")?.let { (it * 1000).toLong() },
            area = details.info["area_type"]?.let { name -> AreaType.entries.find { it.name == name } },
            period = details.info["cpcb_period"]?.let { name -> LimitPeriod.entries.find { it.name == name } },
            laeqDb = details.number("laeq_db"),
            minDb = details.number("minimum_laeq_db"),
            maxDb = details.number("maximum_laeq_db"),
            l10Db = details.number("l10_db"),
            l50Db = details.number("l50_db"),
            l90Db = details.number("l90_db"),
            noiseClimateDb = details.number("noise_climate_db"),
            noisePollutionLevelDb = details.number("noise_pollution_level_db"),
            trafficNoiseIndexDb = details.number("traffic_noise_index_db"),
            quality = details.info["quality_findings"]?.let(::parseQuality),
            levels = details.levels,
            saved = details.measurement,
            samplingIntervalMillis = details.number("sampling_interval_s")?.let { Math.round(it * 1000).toInt() },
            savedScore = details.info["quality_score"]?.toIntOrNull(),
        )

        private fun parseInstant(text: String): Long? = runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()

        /** Null unless there is exactly one known finding per factor, as the app writes them. */
        internal fun parseQuality(text: String): Quality? {
            val findings = text.split(' ').filter { it.isNotEmpty() }.map { name ->
                QualityFinding.entries.find { it.name == name } ?: return null
            }
            if (findings.map { it.factor }.toSet() != QualityFactor.entries.toSet() || findings.size != QualityFactor.entries.size) {
                return null
            }
            return Quality(findings)
        }
    }
}
