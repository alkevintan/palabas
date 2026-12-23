package com.aktivesolutions.palabas.drive

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

data class Video(val title: String, val url: String, val size: Long)

/** The message is written for the person holding the phone. */
class DriveException(message: String) : IOException(message)

/**
 * Finds the streamable address of a Drive file shared as "Anyone with the link".
 *
 * Google does not document this download address and could change it. Everything that depends on it is here.
 */
class DriveSource(private val http: OkHttpClient, base: String = "https://drive.usercontent.google.com/") {
    private val base = base.toHttpUrl()

    suspend fun find(link: String): Video = when (val parsed = DriveLink.parse(link)) {
        is DriveLink.File -> check(parsed)
        DriveLink.Folder -> throw DriveException("That is a folder. Open it and copy the link of one video.")
        DriveLink.Document -> throw DriveException("That is a Google document, not a video.")
        DriveLink.NotDrive -> throw DriveException("That is not a Google Drive link.")
    }

    /** `confirm=t` skips the page that warns about files too large for Google's virus scan. */
    private fun address(file: DriveLink.File): HttpUrl = base.newBuilder()
        .addPathSegment("download")
        .addQueryParameter("id", file.id)
        .addQueryParameter("export", "download")
        .addQueryParameter("confirm", "t")
        .apply { file.resourceKey?.let { addQueryParameter("resourcekey", it) } }
        .build()

    private suspend fun check(file: DriveLink.File): Video = withContext(Dispatchers.IO) {
        val url = address(file)
        try {
            // Two bytes are enough to learn the name, type and size.
            http.newCall(Request.Builder().url(url).header("Range", "bytes=0-1").build()).execute().use { read(it, url) }
        } catch (e: DriveException) {
            throw e
        } catch (e: IOException) {
            throw DriveException("The TV could not reach Google Drive. Check its internet connection.")
        }
    }

    private fun read(response: Response, url: HttpUrl): Video {
        val type = response.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase()
        if (response.request.url.host == "accounts.google.com" || response.code in listOf(401, 403, 404)) {
            val page = if (type == "text/html") response.peekBody(PAGE_LIMIT).string() else ""
            throw DriveException(if (overLimit(page)) OVER_LIMIT else NOT_SHARED)
        }
        if (response.code == 429) throw DriveException(OVER_LIMIT)
        if (response.code == 416) throw DriveException("That file is empty.")
        val name = response.header("Content-Disposition")?.let(::fileName)
        if (name == null) {
            // Google answered with a page instead of the file.
            val page = if (type == "text/html") response.peekBody(PAGE_LIMIT).string() else ""
            throw DriveException(if (overLimit(page)) OVER_LIMIT else "Google Drive did not hand over the file (${response.code}).")
        }
        if (response.code != 206) throw DriveException("Google Drive did not hand over the file (${response.code}).")
        val extension = name.substringAfterLast('.', "").lowercase()
        if (!type.startsWith("video/") && extension !in VIDEO_EXTENSIONS) throw DriveException("\"$name\" is not a video.")
        val size = response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull() ?: 0L
        return Video(if (extension in VIDEO_EXTENSIONS) name.substringBeforeLast('.') else name, url.toString(), size)
    }

    private fun overLimit(page: String) = "quota" in page.lowercase() || "too many users" in page.lowercase()

    companion object {
        private const val PAGE_LIMIT = 64L * 1024
        private const val NOT_SHARED =
            "Google Drive will not open that file. In Drive, set sharing to \"Anyone with the link\" and check it was not deleted."
        private const val OVER_LIMIT = "Too many people have opened that file today. Google blocks it for up to 24 hours."
        private val VIDEO_EXTENSIONS =
            setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "ts", "m2ts", "mts", "mpg", "mpeg", "3gp", "flv", "ogv", "wmv")

        /** Prefers the UTF-8 `filename*` form, which carries names outside plain Latin text. */
        fun fileName(disposition: String): String? {
            val encoded = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE).find(disposition)?.groupValues?.get(1)
            // A plus sign is a real plus here, but URLDecoder would turn it into a space.
            if (encoded != null) runCatching { return java.net.URLDecoder.decode(encoded.trim().replace("+", "%2B"), "UTF-8") }
            return Regex("filename=\"((?:[^\"\\\\]|\\\\.)*)\"").find(disposition)?.groupValues?.get(1)?.replace(Regex("\\\\(.)"), "$1")
                ?: Regex("filename=([^;\"]+)").find(disposition)?.groupValues?.get(1)?.trim()
        }
    }
}
