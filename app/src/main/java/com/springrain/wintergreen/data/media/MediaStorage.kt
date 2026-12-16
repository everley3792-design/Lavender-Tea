package com.springrain.wintergreen.data.media

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.springrain.wintergreen.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 將使用者從相簿挑選的圖片／影片複製到 App 私有目錄（filesDir/media），
 * 持久化成 file:// URI，避免相簿授權過期後失效。
 */
class MediaStorage(private val context: Context) {

    private val mediaDir get() = File(context.filesDir, "media").apply { mkdirs() }
    val voiceDir get() = File(context.filesDir, "voice").apply { mkdirs() }

    suspend fun importFromPicker(uri: Uri): Pair<String, MediaType>? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        val type = if (mime.startsWith("video")) MediaType.VIDEO else MediaType.IMAGE
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: if (type == MediaType.VIDEO) "mp4" else "jpg"
        val target = File(mediaDir, "${UUID.randomUUID()}.$ext")
        runCatching {
            resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return@withContext null
            Uri.fromFile(target).toString() to type
        }.getOrNull()
    }

    fun newVoiceFile(): File = File(voiceDir, "voice_${System.currentTimeMillis()}.m4a")

    suspend fun deleteIfOwned(uri: String?) = withContext(Dispatchers.IO) {
        if (uri == null) return@withContext
        val path = Uri.parse(uri).path ?: return@withContext
        val f = File(path)
        if (f.absolutePath.startsWith(context.filesDir.absolutePath)) f.delete()
    }
}
