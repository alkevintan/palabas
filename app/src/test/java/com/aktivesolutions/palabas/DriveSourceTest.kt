package com.aktivesolutions.palabas

import com.aktivesolutions.palabas.drive.DriveException
import com.aktivesolutions.palabas.drive.DriveSource
import com.aktivesolutions.palabas.drive.Video
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveSourceTest {
    private val google = MockWebServer()
    private val drive = DriveSource(OkHttpClient(), google.url("/").toString())
    private val link = "https://drive.google.com/file/d/1l_5RK28JRL19wpT22B/view?resourcekey=0-key"

    @After fun close() = google.shutdown()

    private fun file(name: String, type: String) = MockResponse().setResponseCode(206).setBody("ab")
        .setHeader("Content-Type", type)
        .setHeader("Content-Disposition", name)
        .setHeader("Content-Range", "bytes 0-1/5000000000")

    private fun page(code: Int, html: String) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "text/html; charset=utf-8").setBody(html)

    private fun find(response: MockResponse): Video {
        google.enqueue(response)
        return runBlocking { drive.find(link) }
    }

    private fun refusal(response: MockResponse) = assertThrows(DriveException::class.java) { find(response) }.message!!

    @Test fun video() {
        val video = find(file("attachment; filename=\"Beach day.2024.mp4\"", "video/mp4"))
        assertEquals("Beach day.2024", video.title)
        assertEquals(5_000_000_000, video.size)
        assertEquals(google.url("/download?id=1l_5RK28JRL19wpT22B&export=download&confirm=t&resourcekey=0-key").toString(), video.url)
        assertEquals("bytes=0-1", google.takeRequest().getHeader("Range"))
    }

    @Test fun videoWithAVagueType() =
        assertEquals("film", find(file("attachment; filename=\"film.mkv\"", "application/octet-stream")).title)

    @Test fun utf8Name() = assertEquals(
        "Año + niño",
        find(file("attachment; filename=\"A_o.mp4\"; filename*=UTF-8''A%C3%B1o%20+%20ni%C3%B1o.mp4", "video/mp4")).title,
    )

    @Test fun refusals() {
        assertTrue("not a video" in refusal(file("attachment; filename=\"notes.pdf\"", "application/pdf")))
        assertTrue("Anyone with the link" in refusal(page(404, "<title>Error 404 (Not Found)!!1</title>")))
        assertTrue("Anyone with the link" in refusal(page(403, "no access")))
        assertTrue("Too many people" in refusal(page(200, "<title>Google Drive - Quota exceeded</title>")))
        assertTrue("Too many people" in refusal(page(403, "Too many users have viewed or downloaded this file recently")))
        assertTrue("did not hand over" in refusal(page(200, "something new")))
        assertTrue("did not hand over" in refusal(page(500, "")))
    }

    @Test fun offline() {
        google.shutdown()
        val message = assertThrows(DriveException::class.java) { runBlocking { drive.find(link) } }.message!!
        assertTrue("could not reach" in message)
    }
}
