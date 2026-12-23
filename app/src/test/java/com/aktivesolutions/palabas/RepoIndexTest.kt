package com.aktivesolutions.palabas

import com.aktivesolutions.palabas.update.RepoIndex
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepoIndexTest {
    private val sha = "a".repeat(64)
    private fun version(code: Int) =
        """"v$code":{"manifest":{"versionCode":$code,"versionName":"1.$code"},"file":{"name":"/app_$code.apk","sha256":"$sha","size":5}}"""
    private val index = JSONObject("""{"packages":{"app":{"versions":{${version(2)},${version(3)}}}}}""")

    @Test
    fun `offers the newest version above the installed one`() {
        val release = RepoIndex.latest(index, "app", 1, 31)!!
        assertEquals(3L, release.versionCode)
        assertEquals("${RepoIndex.URL}/app_3.apk", release.apkUrl)
    }

    @Test
    fun `offers nothing when up to date or unlisted`() {
        assertNull(RepoIndex.latest(index, "app", 3, 31))
        assertNull(RepoIndex.latest(index, "other", 1, 31))
    }
}
