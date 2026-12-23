package com.aktivesolutions.palabas

import android.app.Application
import android.util.Log
import com.aktivesolutions.palabas.drive.DriveSource
import com.aktivesolutions.palabas.phone.HomeNetwork
import com.aktivesolutions.palabas.phone.PhoneServer
import com.aktivesolutions.palabas.update.Updates
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient

class PalabasApp : Application() {
    val http: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    }
    val screening = Screening()
    val network by lazy { HomeNetwork(this) }
    val updates by lazy { Updates(this, http) }

    /** Kept between launches so a bookmarked page goes on working. */
    val key: String by lazy {
        val saved = getSharedPreferences("phone", MODE_PRIVATE)
        saved.getString("key", null) ?: newKey().also { saved.edit().putString("key", it).apply() }
    }

    private val drive by lazy { DriveSource(http) }
    private val server by lazy {
        PhoneServer(key, assets.open("phone.html").bufferedReader().use { it.readText() }, screening, drive::find)
    }

    private val listening = MutableStateFlow<Int?>(null)
    /** The port phones connect to, or null while the server is not running. */
    val port: StateFlow<Int?> = listening

    // One thread, so a quick exit and return cannot start the server before the old one has stopped.
    private val serverThread = Executors.newSingleThreadExecutor()

    fun openDoors() {
        network.start()
        serverThread.execute {
            listening.value = try {
                server.start(PhoneServer.PORT)
            } catch (e: Exception) {
                Log.e("Palabas", "The phone page could not start", e)
                null
            }
        }
    }

    fun closeDoors() {
        network.stop()
        serverThread.execute {
            listening.value = null
            server.stop()
        }
    }

    private fun newKey(): String {
        // No characters that look alike, because the address can also be typed.
        val letters = "abcdefghjkmnpqrstuvwxyz23456789"
        val random = SecureRandom()
        return String(CharArray(6) { letters[random.nextInt(letters.length)] })
    }
}
