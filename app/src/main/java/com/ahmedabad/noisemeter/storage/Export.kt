package com.ahmedabad.noisemeter.storage

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.app.ShareCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

private const val CSV_TYPE = "text/csv"

/** Where [copyToDownloads] puts the files, as shown to the user. */
val EXPORT_FOLDER = "${Environment.DIRECTORY_DOWNLOADS}/MyNoiseApp"

/** Opens Android's share sheet with [data], one of the measurement's files, and the info file. */
fun Context.share(measurement: SavedMeasurement, data: File) {
    val builder = ShareCompat.IntentBuilder(this)
        .setType(if (data == measurement.csv) CSV_TYPE else "*/*")
        .setSubject(measurement.folder.name)
    for (file in listOf(data, measurement.info)) {
        builder.addStream(FileProvider.getUriForFile(this, "$packageName.files", file))
    }
    builder.startChooser()
}

/** Opens Android's share sheet with all files of the measurement. */
fun Context.shareAll(measurement: SavedMeasurement) {
    val builder = ShareCompat.IntentBuilder(this).setType("*/*").setSubject(measurement.folder.name)
    for (file in listOf(measurement.csv, measurement.geoJson, measurement.info)) {
        builder.addStream(FileProvider.getUriForFile(this, "$packageName.files", file))
    }
    builder.startChooser()
}

/**
 * Copies all files of a measurement to [EXPORT_FOLDER]. Do not call it on the main thread. Below
 * Android 10 this would need a storage permission, so only sharing is offered there.
 */
@RequiresApi(Build.VERSION_CODES.Q)
fun Context.copyToDownloads(measurement: SavedMeasurement): Boolean = try {
    for (file in listOf(measurement.csv, measurement.geoJson, measurement.info)) copyToDownloads(file)
    true
} catch (_: IOException) {
    false
} catch (_: IllegalStateException) { // MediaStore's answer when it cannot create the file
    false
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun Context.copyToDownloads(file: File) {
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
        // Android can add another extension if it does not know the type, but not to octet-stream.
        put(MediaStore.MediaColumns.MIME_TYPE, if (file.extension == "csv") CSV_TYPE else "application/octet-stream")
        put(MediaStore.MediaColumns.RELATIVE_PATH, EXPORT_FOLDER)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("Cannot create ${file.name}")
    try {
        val out = contentResolver.openOutputStream(uri) ?: throw IOException("Cannot open $uri")
        out.use { target -> file.inputStream().use { it.copyTo(target) } }
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    } catch (e: IOException) {
        contentResolver.delete(uri, null, null)
        throw e
    }
}
