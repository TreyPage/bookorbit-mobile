package com.vangeaux.lagrange
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
class NativeToolControlsTest {
    @Test fun usesNewServerEndpoints() = runTest {
        val calls = mutableListOf<Pair<String,String>>()
        val api = NativeServerApi { path, method, _ ->
            calls.add(method to path)
            if (path.endsWith("/history")) "[]" else "{}"
        }
        api.verificationControl("pause")
        api.verifyFile(12)
        api.verificationHistory(12)
        api.verificationProviders()
        api.chapterReviewPage(2)
        api.dismissChapterReview(7)
        assertEquals("POST" to "/api/v1/maintenance/content-verification/background/pause", calls[0])
        assertEquals("POST" to "/api/v1/maintenance/content-verification/12/verify", calls[1])
        assertEquals("GET" to "/api/v1/maintenance/content-verification/12/history", calls[2])
        assertEquals("GET" to "/api/v1/maintenance/content-verification/background/providers", calls[3])
        assertTrue(calls[4].second.contains("category=needs_review&page=2"))
        assertEquals("DELETE" to "/api/v1/chapter-health/lookups/7", calls[5])
    }
}
