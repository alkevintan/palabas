package com.aktivesolutions.palabas.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import org.json.JSONObject

/**
 * Self-update from the app registry (an F-Droid repo). The repo's signature is checked against the pinned key, the
 * APK against the index's sha256, and Android's own prompt confirms the install.
 */
class Updates(private val context: Context, private val http: OkHttpClient) {

    /** The newer published build, once [check] has found one. */
    val available = MutableStateFlow<Release?>(null)

    /** Why the last install attempt failed, for the update screen. */
    val failure = MutableStateFlow<String?>(null)

    suspend fun check() = withContext(Dispatchers.IO) {
        runCatching {
            val jar = File.createTempFile("entry", ".jar", context.cacheDir)
            val entry = try {
                jar.writeBytes(fetch("${RepoIndex.URL}/entry.jar", 1L shl 20))
                RepoIndex.readEntry(jar)
            } finally {
                jar.delete()
            }
            val body = fetch(RepoIndex.URL + entry.name, 8L shl 20)
            if (RepoIndex.sha256(body) != entry.sha256) throw IOException("The registry is being updated.")
            val installed = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode
            else @Suppress("DEPRECATION") installed.versionCode.toLong()
            available.value = RepoIndex.latest(JSONObject(String(body)), context.packageName, code, Build.VERSION.SDK_INT)
        }
        // Offline or a bad answer just means no update is offered this time.
    }

    /** The body at [url], refusing anything over [maxBytes]. */
    private fun fetch(url: String, maxBytes: Long): ByteArray =
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val source = response.body.source()
            if (source.request(maxBytes + 1)) throw IOException("Answer too large")
            source.readByteArray()
        }

    /** Downloads [release] into the cache and checks it. [onProgress] gets 0..100. */
    suspend fun download(release: Release, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "palabas-${release.versionCode}.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Download failed (HTTP ${response.code}).")
            val source = response.body.source()
            val chunk = Buffer()
            var done = 0L
            target.outputStream().use { out ->
                while (source.read(chunk, 64 * 1024L) != -1L) {
                    ensureActive()
                    val bytes = chunk.readByteArray()
                    out.write(bytes)
                    digest.update(bytes)
                    done += bytes.size
                    if (release.sizeBytes > 0) onProgress((done * 100 / release.sizeBytes).toInt().coerceIn(0, 100))
                }
            }
        }
        if (RepoIndex.hex(digest.digest()) != release.sha256) {
            target.delete()
            throw IOException("The download was corrupted. Try again.")
        }
        target
    }

    /** Hands [apk] to Android, which asks the viewer to confirm. On success the app is replaced and closed. */
    fun install(apk: File) {
        failure.value = null
        val installer = context.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        val action = "${context.packageName}.INSTALL_STATUS.$id"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    @Suppress("DEPRECATION")
                    val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { failure.value = "Android couldn't show the install prompt." }
                    return
                }
                if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                    failure.value = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed ($status)."
                }
                runCatching { context.unregisterReceiver(this) }
            }
        }
        val filter = IntentFilter(action)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("UnspecifiedRegisterReceiverFlag") context.registerReceiver(receiver, filter)
        try {
            installer.openSession(id).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("palabas.apk", 0, apk.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val status = PendingIntent.getBroadcast(context, id, Intent(action).setPackage(context.packageName), flags)
                session.commit(status.intentSender)
            }
        } catch (e: Exception) {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}
