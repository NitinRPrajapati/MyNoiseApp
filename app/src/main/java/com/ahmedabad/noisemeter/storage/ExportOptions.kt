package com.ahmedabad.noisemeter.storage

/** Which sample time columns the files get. Both were always written before this choice existed. */
enum class TimestampFormat { BOTH, UTC, LOCAL }

/**
 * What the saved files contain. The defaults give exactly the files the app wrote before these options
 * existed; turning one off only leaves columns or rows out, never renames them.
 *
 * @property tagHighSpeed the high_speed column and the samples_high_speed row.
 * @property deviceDetails the phone and sensor rows at the end of the info file.
 */
data class ExportOptions(
    val timestamps: TimestampFormat = TimestampFormat.BOTH,
    val tagHighSpeed: Boolean = true,
    val deviceDetails: Boolean = true,
)
