package com.kuralpay.data.export

import android.content.Context
import android.net.Uri
import com.kuralpay.core.di.IoDispatcher
import com.kuralpay.data.db.RawSampleDao
import com.kuralpay.domain.SourceApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class RawSampleExportFile(
    val format: String = "kural-raw-samples",
    val version: Int = 1,
    val exportedAt: Long,
    val samples: List<RawSampleExport>,
)

@Serializable
data class RawSampleExport(
    val app: String,
    val packageName: String,
    val channelId: String?,
    val category: String?,
    val title: String?,
    val text: String,
    val postedAt: Long,
)

/**
 * Writes all raw samples as pretty-printed JSON to a user-chosen document
 * (Storage Access Framework). This file is the input for writing parser rules in Phase 3.
 */
@Singleton
class RawSampleExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: RawSampleDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    /** @return number of samples written. */
    suspend fun exportTo(uri: Uri, now: Long = System.currentTimeMillis()): Int = withContext(ioDispatcher) {
        val samples = dao.getAll().map {
            RawSampleExport(
                app = SourceApp.fromPackage(it.packageName).displayName,
                packageName = it.packageName,
                channelId = it.channelId,
                category = it.category,
                title = it.title,
                text = it.text,
                postedAt = it.postedAt,
            )
        }
        val payload = json.encodeToString(RawSampleExportFile.serializer(), RawSampleExportFile(exportedAt = now, samples = samples))
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Cannot open $uri for writing")
        stream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        samples.size
    }
}
