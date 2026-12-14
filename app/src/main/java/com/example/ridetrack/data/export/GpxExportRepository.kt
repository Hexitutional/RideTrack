package com.example.ridetrack.data.export

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes an exported GPX document to a user-chosen URI (Storage Access Framework), so
 * the app needs no storage permission and the ride only leaves the device on an
 * explicit export action.
 */
@Singleton
class GpxExportRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    suspend fun writeTo(uri: Uri, gpx: String): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(gpx.toByteArray(Charsets.UTF_8))
                true
            } ?: false
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
