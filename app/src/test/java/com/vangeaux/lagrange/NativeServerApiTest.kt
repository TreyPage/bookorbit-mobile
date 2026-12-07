package com.vangeaux.lagrange

import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeServerApiTest {
    private val candidate = NativeRequestCandidate("A Book", listOf("An Author"), "openlibrary", "work-123", isbn13 = "9781234567890")
    private val both = setOf(NativeRequestMedium.EBOOK, NativeRequestMedium.AUDIOBOOK)

    @Test fun searchEncodesInputAndRequestsBothMedia() {
        val path = nativeMetadataSearchPath("A & B", "C/D", "", both)
        assertTrue(path.contains("title=A+%26+B"))
        assertTrue(path.contains("author=C%2FD"))
        assertTrue(path.contains("mediaKinds=ebook%2Caudiobook"))
        assertTrue(path.contains("resultsPerProvider=5"))
    }

    @Test fun parsesCandidatesAndSkipsStatusEventsAndDuplicates() {
        val candidateEvent = """data: {"provider":"openlibrary","providerId":"1","title":"A Book","authors":["An Author"],"isbn13":null}"""
        val stream = "event: provider-status\ndata: {\"provider\":\"openlibrary\",\"status\":\"complete\"}\n\n" +
            candidateEvent + "\n\n" + candidateEvent + "\n\ndata: invalid\n"
        val results = parseNativeMetadataCandidates(stream)
        assertEquals(1, results.size)
        assertEquals("A Book", results.single().title)
        assertEquals(listOf("An Author"), results.single().authors)
        assertNull(results.single().isbn13)
    }

    @Test fun requestPayloadUsesSingleAndPairContracts() {
        val single = nativeRequestPayload(candidate, setOf(NativeRequestMedium.EBOOK))
        assertEquals("ebook", single.getString("mediaKind"))
        assertEquals("openlibrary", single.getString("providerKey"))
        assertFalse(single.has("ebook"))
        val pair = nativeRequestPayload(candidate, both)
        assertFalse(pair.has("mediaKind"))
        assertNotNull(pair.getJSONObject("ebook"))
        assertNotNull(pair.getJSONObject("audiobook"))
        assertEquals("An Author", pair.getJSONArray("authors").getString(0))
    }

    @Test fun availabilityHonorsOwnedAndSubscribedAndOrder() = runTest {
        val api = NativeServerApi { path, method, body ->
            assertEquals("/api/v1/book-requests/availability", path)
            assertEquals("POST", method)
            val items = JSONObject(body!!).getJSONArray("items")
            assertEquals("ebook", items.getJSONObject(0).getString("mediaKind"))
            assertEquals("audiobook", items.getJSONObject(1).getString("mediaKind"))
            """[{"ownedBookId":12,"alreadySubscribed":false},{"ownedBookId":null,"alreadySubscribed":true}]"""
        }
        val result = api.availability(candidate, NativeRequestMedium.entries)
        assertTrue(result.getValue(NativeRequestMedium.EBOOK).owned)
        assertFalse(result.getValue(NativeRequestMedium.EBOOK).canRequest)
        assertTrue(result.getValue(NativeRequestMedium.AUDIOBOOK).alreadySubscribed)
        assertFalse(result.getValue(NativeRequestMedium.AUDIOBOOK).canRequest)
    }

    @Test fun submissionSelectsPairEndpoint() = runTest {
        val api = NativeServerApi { path, method, body ->
            assertEquals("/api/v1/book-requests/pairs", path)
            assertEquals("POST", method)
            assertTrue(JSONObject(body!!).has("audiobook"))
            "{}"
        }
        api.submit(candidate, both)
    }

    @Test fun chapterToolQueuesEligibleAndReviewUsesPatch() = runTest {
        val requests = mutableListOf<Triple<String, String, String?>>()
        val api = NativeServerApi { path, method, body -> requests += Triple(path, method, body); "{}" }
        api.start(NativeTool.CHAPTERS)
        api.review(7, "false_positive")
        assertEquals("/api/v1/chapter-health/lookups", requests[0].first)
        assertTrue(JSONObject(requests[0].third!!).getBoolean("allEligible"))
        assertEquals("PATCH", requests[1].second)
        assertEquals("/api/v1/maintenance/content-verification/7/review", requests[1].first)
        assertEquals("false_positive", JSONObject(requests[1].third!!).getString("reviewStatus"))
    }

    @Test fun activeStateIncludesProviderWaitingAndQueuedChapters() {
        assertTrue(nativeToolIsRunning(NativeTool.VERIFICATION, JSONObject().put("status", "waiting_for_provider")))
        assertTrue(nativeToolIsRunning(NativeTool.CHAPTERS, JSONObject().put("queued", 1)))
        assertFalse(nativeToolIsRunning(NativeTool.CHAPTERS, JSONObject().put("queued", 0).put("processing", JSONObject.NULL)))
        assertFalse(nativeToolIsRunning(NativeTool.INTEGRITY, JSONObject().put("status", "completed")))
    }
}
