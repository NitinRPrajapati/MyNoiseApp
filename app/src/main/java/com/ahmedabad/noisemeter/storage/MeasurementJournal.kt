package com.ahmedabad.noisemeter.storage

import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.calibration.CalibrationMethod
import com.ahmedabad.noisemeter.calibration.CalibrationPoint
import com.ahmedabad.noisemeter.location.GeoFix
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.measurement.RecordedSample
import com.ahmedabad.noisemeter.measurement.SampleTag
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.time.DateTimeException
import java.time.ZoneId

/**
 * Copies a running measurement to [file], so that it survives if Android ends the app before Stop.
 * The format is internal: change [VERSION] with it. Shared files are written from a [MeasurementRecord].
 *
 * The file is created with the first sample. After a write error nothing more is written, because
 * samples behind a damaged one could not be read; the measurement itself carries on in memory.
 *
 * @param samplesFrom the measurement's samples from an index to the latest.
 * @param recordOf describes the measurement; its details become the start of the file.
 */
class MeasurementJournal internal constructor(
    private val file: File,
    private val samplesFrom: (Int) -> List<RecordedSample>,
    private val recordOf: (List<RecordedSample>) -> MeasurementRecord,
) {
    private var out: DataOutputStream? = null
    private var written = 0
    private var closed = false

    /** Writes the samples added since the last call. Not for the main thread. */
    @Synchronized
    fun catchUp() {
        if (closed) return
        val samples = samplesFrom(written)
        if (samples.isEmpty()) return
        try {
            val target = out ?: open(samples)
            samples.forEach(target::writeSample)
            target.flush()
            written += samples.size
        } catch (_: IOException) {
            close()
        }
    }

    private fun open(samples: List<RecordedSample>): DataOutputStream {
        file.parentFile?.mkdirs()
        return DataOutputStream(file.outputStream().buffered()).also {
            out = it
            it.writeHeader(recordOf(samples))
        }
    }

    /** Writes what is left and closes the file, which stays until [delete]. */
    @Synchronized
    internal fun finish() {
        catchUp()
        close()
    }

    @Synchronized
    internal fun delete() {
        close()
        file.delete()
    }

    private fun close() {
        closed = true
        try {
            out?.close()
        } catch (_: IOException) {
            // Everything that could be written has been.
        }
        out = null
    }
}

private const val VERSION = 2

/**
 * Reads a journal, leaving out a last sample that was cut off. Null if it holds no complete sample or
 * cannot be understood. Throws IOException if the file could not be read this time.
 */
internal fun readJournal(file: File): MeasurementRecord? = DataInputStream(file.inputStream().buffered()).use { input ->
    try {
        input.readRecord()
    } catch (_: EOFException) {
        null
    } catch (_: IllegalArgumentException) { // a name that this app version does not know
        null
    } catch (_: DateTimeException) {
        null
    }
}

private fun DataOutputStream.writeHeader(record: MeasurementRecord) {
    writeInt(VERSION)
    writeUTF(record.mode.name)
    writeUTF(record.inputPath.name)
    writeOptional(record.calibration) {
        writeUTF(it.method.name)
        writeInt(it.points.size)
        for (point in it.points) {
            writeDouble(point.referenceDb)
            writeDouble(point.deviceDb)
        }
        writeUTF(it.inputPath.name)
        writeLong(it.epochMillis)
    }
    writeDouble(record.heightM)
    writeLong(record.startedMillis)
    writeOptional(record.area) { writeUTF(it.name) }
    writeUTF(record.zone.id)
    writeInt(record.device.size)
    for ((name, value) in record.device) {
        writeUTF(name)
        writeUTF(value)
    }
    writeInt(record.bands.size)
    for (band in record.bands) {
        writeDouble(band.nominalHz)
        writeDouble(band.centreHz)
    }
}

private fun DataInputStream.readRecord(): MeasurementRecord? {
    if (readInt() != VERSION) return null
    val mode = SamplingMode.valueOf(readUTF())
    val inputPath = InputPath.valueOf(readUTF())
    val calibration = readOptional {
        Calibration(
            CalibrationMethod.valueOf(readUTF()),
            List(readInt()) { CalibrationPoint(readDouble(), readDouble()) },
            InputPath.valueOf(readUTF()),
            readLong(),
        )
    }
    val heightM = readDouble()
    val startedMillis = readLong()
    val area = readOptional { AreaType.valueOf(readUTF()) }
    val zone = ZoneId.of(readUTF())
    val device = List(readInt()) { readUTF() to readUTF() }
    val bands = List(readInt()) { ThirdOctaveBand(readDouble(), readDouble()) }
    val samples = buildList {
        try {
            while (true) add(readSample(bands.size))
        } catch (_: EOFException) {
            // The end, or a sample that was being written when the app was ended.
        }
    }
    if (samples.isEmpty()) return null
    return MeasurementRecord(
        samples, bands, mode, inputPath, calibration, heightM, startedMillis, area, device, zone,
    )
}

private fun DataOutputStream.writeSample(sample: RecordedSample) {
    writeDouble(sample.level.laeqDb)
    sample.level.bandLeqDb.forEach(::writeDouble)
    writeLong(sample.tag.epochMillis)
    writeOptional(sample.tag.fix) { fix ->
        writeDouble(fix.latitude)
        writeDouble(fix.longitude)
        writeOptional(fix.accuracyM, ::writeFloat)
        writeOptional(fix.speedMps, ::writeFloat)
        writeOptional(fix.altitudeM, ::writeDouble)
        writeLong(fix.timeMillis)
    }
    writeOptional(sample.tag.headingDeg, ::writeInt)
    writeOptional(sample.tag.heldCorrectly, ::writeBoolean)
}

private fun DataInputStream.readSample(bandCount: Int) = RecordedSample(
    LevelSample(readDouble(), DoubleArray(bandCount) { readDouble() }),
    SampleTag(
        epochMillis = readLong(),
        fix = readOptional {
            GeoFix(
                latitude = readDouble(),
                longitude = readDouble(),
                accuracyM = readOptional(::readFloat),
                speedMps = readOptional(::readFloat),
                altitudeM = readOptional(::readDouble),
                timeMillis = readLong(),
            )
        },
        headingDeg = readOptional(::readInt),
        heldCorrectly = readOptional(::readBoolean),
    ),
)

private fun <T : Any> DataOutputStream.writeOptional(value: T?, write: (T) -> Unit) {
    writeBoolean(value != null)
    if (value != null) write(value)
}

private fun <T : Any> DataInputStream.readOptional(read: () -> T): T? = if (readBoolean()) read() else null
