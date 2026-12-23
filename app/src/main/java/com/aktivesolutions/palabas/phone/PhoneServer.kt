package com.aktivesolutions.palabas.phone

import com.aktivesolutions.palabas.Programme
import com.aktivesolutions.palabas.Screening
import com.aktivesolutions.palabas.drive.DriveException
import com.aktivesolutions.palabas.drive.DriveLink
import com.aktivesolutions.palabas.drive.Video
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.withCharset
import io.ktor.server.application.ApplicationCall
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readBuffer
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.io.readByteArray
import org.json.JSONArray
import org.json.JSONObject

/** The web page phones open. Every address starts with [key], which only the QR code gives out. */
class PhoneServer(
    private val key: String,
    private val page: String,
    private val screening: Screening,
    private val find: suspend (String) -> Video,
) {
    private var server: EmbeddedServer<*, *>? = null

    /** Starts listening and returns the port. Keeps to [preferredPort] so a bookmarked page goes on working. */
    fun start(preferredPort: Int): Int {
        stop()
        val port = if (isFree(preferredPort)) preferredPort else ServerSocket(0).use { it.localPort }
        server = embeddedServer(CIO, port = port, host = "0.0.0.0") {
            routing {
                get("/$key") {
                    call.response.header("Cache-Control", "no-store")
                    call.response.header("Referrer-Policy", "no-referrer")
                    call.respondText(page, ContentType.Text.Html.withCharset(Charsets.UTF_8))
                }
                get("/$key/state") { call.json(stateJson(screening.programme.value)) }
                post("/$key/play") { take(call, screening::play) }
                post("/$key/queue") { take(call, screening::enqueue) }
            }
        }.start(wait = false)
        return port
    }

    fun stop() {
        server?.stop(gracePeriodMillis = 0, timeoutMillis = 500)
        server = null
    }

    /** Checks the pasted links, hands the good ones over, and reports the bad ones by line. */
    private suspend fun take(call: ApplicationCall, accept: (List<Video>) -> Unit) {
        val body = call.receiveChannel().readBuffer(MAX_BODY + 1L).readByteArray()
        if (body.size > MAX_BODY) return call.fail(HttpStatusCode.PayloadTooLarge, "That is too much text. Paste fewer links.")
        val links = DriveLink.split(body.decodeToString())
        if (links.isEmpty()) return call.fail(HttpStatusCode.BadRequest, "Paste a Google Drive link first.")
        if (links.size > MAX_LINKS) return call.fail(HttpStatusCode.BadRequest, "Paste up to $MAX_LINKS links at a time.")

        val results = coroutineScope {
            links.map { link ->
                async {
                    try {
                        find(link) to null
                    } catch (e: DriveException) {
                        null to e.message
                    }
                }
            }.awaitAll()
        }
        val videos = results.mapNotNull { it.first }
        accept(videos)
        val errors = results.mapIndexedNotNull { i, (_, error) ->
            error?.let { if (links.size == 1) it else "Link ${i + 1}: $it" }
        }
        call.json(
            stateJson(screening.programme.value)
                .put("added", JSONArray(videos.map { it.title }))
                .put("errors", JSONArray(errors)),
        )
    }

    private suspend fun ApplicationCall.fail(status: HttpStatusCode, message: String) =
        json(stateJson(screening.programme.value).put("added", JSONArray()).put("errors", JSONArray(listOf(message))), status)

    private suspend fun ApplicationCall.json(body: JSONObject, status: HttpStatusCode = HttpStatusCode.OK) {
        response.header("Cache-Control", "no-store")
        respondText(body.toString(), ContentType.Application.Json, status)
    }

    private fun stateJson(programme: Programme) = JSONObject()
        .put("now", programme.now?.video?.title ?: JSONObject.NULL)
        .put("next", JSONArray(programme.next.map { it.video.title }))

    private fun isFree(port: Int) = runCatching {
        ServerSocket().use {
            it.reuseAddress = true
            it.bind(InetSocketAddress(port))
        }
    }.isSuccess

    companion object {
        const val PORT = 8765
        const val MAX_BODY = 16 * 1024
        const val MAX_LINKS = 20
    }
}
