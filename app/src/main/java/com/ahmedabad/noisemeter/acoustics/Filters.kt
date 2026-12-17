package com.ahmedabad.noisemeter.acoustics

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Second-order IIR section (transposed direct form II). Holds state, so use one instance per stream. */
internal class Biquad(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
) {
    private var s1 = 0.0
    private var s2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + s1
        s1 = b1 * x - a1 * y + s2
        s2 = b2 * x - a2 * y
        return y
    }

    /** Returns this section scaled to unity gain at [omega] radians per sample. */
    fun normalizedAt(omega: Double): Biquad {
        val numerator = hypot(
            b0 + b1 * cos(omega) + b2 * cos(2 * omega),
            b1 * sin(omega) + b2 * sin(2 * omega),
        )
        val denominator = hypot(
            1 + a1 * cos(omega) + a2 * cos(2 * omega),
            a1 * sin(omega) + a2 * sin(2 * omega),
        )
        val scale = denominator / numerator
        return Biquad(b0 * scale, b1 * scale, b2 * scale, a1, a2)
    }
}

internal class FilterCascade(private val sections: Array<Biquad>) {
    fun process(x: Double): Double {
        var y = x
        for (section in sections) y = section.process(y)
        return y
    }
}

/**
 * A-weighting filter: the IEC 61672-1 analogue poles mapped with the bilinear transform, 0 dB at 1 kHz.
 * The mapping makes it read progressively low near the Nyquist frequency.
 */
internal fun aWeightingFilter(sampleRate: Int): FilterCascade {
    fun pole(hz: Double): Double {
        val k = 2.0 * sampleRate
        val w = 2 * PI * hz
        return (k - w) / (k + w)
    }

    val p1 = pole(20.598997)
    val p2 = pole(107.65265)
    val p3 = pole(737.86223)
    val p4 = pole(12194.217)
    val oneKhz = 2 * PI * 1000.0 / sampleRate
    return FilterCascade(
        arrayOf(
            Biquad(1.0, -2.0, 1.0, -2 * p1, p1 * p1).normalizedAt(oneKhz),
            Biquad(1.0, -2.0, 1.0, -(p2 + p3), p2 * p3).normalizedAt(oneKhz),
            Biquad(1.0, 2.0, 1.0, -2 * p4, p4 * p4).normalizedAt(oneKhz),
        ),
    )
}

/**
 * Third-order-prototype Butterworth band-pass with -3 dB points at [lowHz] and [highHz].
 * Close to Nyquist the lower skirt gets shallower: at 48 kHz the 20 kHz band rejects a 16 kHz tone
 * by only 12 dB, against 15 dB or more between all other neighbouring bands.
 */
internal fun bandPassFilter(lowHz: Double, highHz: Double, sampleRate: Int): FilterCascade {
    require(lowHz > 0 && lowHz < highHz && highHz < sampleRate / 2.0) {
        "Band $lowHz-$highHz Hz does not fit a sample rate of $sampleRate Hz"
    }
    val k = 2.0 * sampleRate
    // Prewarp the edges so they land exactly where requested after the bilinear transform.
    val w1 = k * tan(PI * lowHz / sampleRate)
    val w2 = k * tan(PI * highHz / sampleRate)
    val bandwidth = w2 - w1
    val centreSquared = w1 * w2
    val centreOmega = 2 * atan(sqrt(centreSquared) / k)

    // Each analogue pole (and its conjugate) becomes one section, with zeros at DC and Nyquist.
    fun section(re: Double, im: Double): Biquad {
        val d = (k - re) * (k - re) + im * im
        val zRe = ((k + re) * (k - re) - im * im) / d
        val zMagnitudeSquared = ((k + re) * (k + re) + im * im) / d
        return Biquad(1.0, 0.0, -1.0, -2 * zRe, zMagnitudeSquared).normalizedAt(centreOmega)
    }

    // Low-pass prototype poles p = -1 and -1/2 ± i√3/2; band-pass poles solve s² - pBs + w0² = 0.
    val realPoleIm = sqrt(4 * centreSquared - bandwidth * bandwidth) / 2
    val pRe = -0.5 * bandwidth
    val pIm = sqrt(3.0) / 2 * bandwidth
    val discRe = pRe * pRe - pIm * pIm - 4 * centreSquared
    val discIm = 2 * pRe * pIm
    val r = hypot(discRe, discIm)
    val rootRe = sqrt((r + discRe) / 2)
    val rootIm = -sqrt((r - discRe) / 2) // discIm is always negative
    return FilterCascade(
        arrayOf(
            section(-bandwidth / 2, realPoleIm),
            section((pRe + rootRe) / 2, (pIm + rootIm) / 2),
            section((pRe - rootRe) / 2, (pIm - rootIm) / 2),
        ),
    )
}
