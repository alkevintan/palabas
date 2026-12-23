package com.aktivesolutions.palabas

import com.aktivesolutions.palabas.drive.DriveException
import com.aktivesolutions.palabas.drive.Video
import com.aktivesolutions.palabas.phone.PhoneServer
import java.net.ServerSocket
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneServerTest {
    private val screening = Screening()
    private val server = PhoneServer("k3y", "<h1>Paste ñ</h1>", screening) { link ->
        if ("bad" in link) throw DriveException("No good.") else Video(link.substringAfterLast('/'), link, 1)
    }
    private val port = server.start(ServerSocket(0).use { it.localPort })
    private val http = OkHttpClient()

    @After fun close() = server.stop()

    private fun get(path: String) = http.newCall(Request.Builder().url("http://127.0.0.1:$port$path").build()).execute()
        .use { it.code to it.body.string() }

    private fun post(path: String, body: String) =
        http.newCall(Request.Builder().url("http://127.0.0.1:$port$path").post(body.toRequestBody()).build()).execute()
            .use { it.code to it.body.string() }

    @Test fun servesThePageOnlyWithTheKey() {
        assertEquals(200 to "<h1>Paste ñ</h1>", get("/k3y"))
        for (path in listOf("/", "/wrong", "/wrong/state", "/state")) assertEquals(404, get(path).first)
        assertEquals(404, post("/wrong/play", "https://d/a").first)
        assertEquals(null, screening.programme.value.now)
    }

    @Test fun playsAndQueues() {
        val played = JSONObject(post("/k3y/play", "https://d/a\nhttps://d/bad\nhttps://d/b").second)
        assertEquals("a", played.getString("now"))
        assertEquals("[\"b\"]", played.getJSONArray("next").toString())
        assertEquals("[\"Link 2: No good.\"]", played.getJSONArray("errors").toString())
        post("/k3y/queue", "https://d/c")
        assertEquals("[\"b\",\"c\"]", JSONObject(get("/k3y/state").second).getJSONArray("next").toString())
    }

    @Test fun nothingUsableLeavesTheTvAlone() {
        assertEquals("[\"No good.\"]", JSONObject(post("/k3y/play", "bad").second).getJSONArray("errors").toString())
        assertEquals(400, post("/k3y/play", "  ").first)
        assertEquals(400, post("/k3y/play", (1..21).joinToString("\n") { "https://d/$it" }).first)
        assertEquals(413, post("/k3y/play", "x".repeat(PhoneServer.MAX_BODY + 1)).first)
        assertTrue(JSONObject(get("/k3y/state").second).isNull("now"))
    }

    @Test fun takesAnotherPortWhenItsOwnIsBusy() {
        val other = PhoneServer("k", "", screening) { throw DriveException("") }
        try {
            assertNotEquals(port, other.start(port))
        } finally {
            other.stop()
        }
    }

    @Test fun restartsOnTheSamePort() {
        server.stop()
        assertEquals(port, server.start(port))
        assertEquals(200, get("/k3y").first)
    }
}
