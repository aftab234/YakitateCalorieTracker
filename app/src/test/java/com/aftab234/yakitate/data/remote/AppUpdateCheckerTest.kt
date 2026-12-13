package com.aftab234.yakitate.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun isNewerVersionComparesSemanticSegmentsProperly() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.4.0", "1.3.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("v1.10.0", "1.9.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.4.0", "1.4.0-debug"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.3.0", "1.4.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("", "1.4.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("unknown", "1.4.0"))
    }

    @Test
    fun checkForUpdateReturnsAvailableWhenRemoteVersionIsNewer() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "version": "1.5.0",
                      "url": "https://github.com/aftab234/YakitateCalorieTracker/releases/tag/v1.5.0",
                      "apk_url": "https://github.com/aftab234/YakitateCalorieTracker/releases/download/v1.5.0/Yakitate-v1.5.0.apk",
                      "notes": "Added Calendar view and SAF Export."
                    }
                    """.trimIndent()
                )
        )
        server.start()
        try {
            val checker = AppUpdateChecker(
                versionUrl = server.url("/yakitate_version.json").toString()
            )
            val result = checker.checkForUpdate(localVersion = "1.4.0")
            assertTrue("Expected UpdateAvailable, got $result", result is UpdateCheckResult.UpdateAvailable)
            val info = (result as UpdateCheckResult.UpdateAvailable).info
            assertEquals("1.5.0", info.version)
            assertEquals(
                "https://github.com/aftab234/YakitateCalorieTracker/releases/download/v1.5.0/Yakitate-v1.5.0.apk",
                info.apkUrl
            )
            assertEquals("Added Calendar view and SAF Export.", info.notes)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun checkForUpdateReturnsUpToDateAndSanitizesUnsafeUrls() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"version": "1.4.0", "url": "https://github.com/aftab234/YakitateCalorieTracker/releases"}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"version": "1.6.0", "url": "http://insecure.example.com/app", "apk_url": "javascript:alert(1)"}""")
        )
        server.start()
        try {
            val checker = AppUpdateChecker(
                versionUrl = server.url("/yakitate_version.json").toString()
            )

            val first = checker.checkForUpdate(localVersion = "1.4.0")
            assertTrue(first is UpdateCheckResult.UpToDate)

            val second = checker.checkForUpdate(localVersion = "1.4.0")
            assertTrue(second is UpdateCheckResult.UpdateAvailable)
            val info = (second as UpdateCheckResult.UpdateAvailable).info
            assertEquals(AppUpdateChecker.DEFAULT_FALLBACK_URL, info.url)
            assertEquals(AppUpdateChecker.DEFAULT_FALLBACK_URL, info.apkUrl)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun checkForUpdateReturnsFailedOnHttpErrorOrMalformedJson() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(200).setBody("not valid json"))
        server.start()
        try {
            val checker = AppUpdateChecker(
                versionUrl = server.url("/yakitate_version.json").toString()
            )
            assertTrue(checker.checkForUpdate("1.4.0") is UpdateCheckResult.Failed)
            assertTrue(checker.checkForUpdate("1.4.0") is UpdateCheckResult.Failed)
        } finally {
            server.shutdown()
        }
    }
}
