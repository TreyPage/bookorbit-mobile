package com.vangeaux.lagrange

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class NativeProgressiveSearchTest {
    @Test fun streamingDeduplicatesAndSkipsStatusWithoutBufferedTransport() = runTest {
        val event = """data: {"provider":"one","providerId":"1","title":"Book"}"""
        val api = NativeServerApi(stream = { flowOf("data: {}", event, event) }, request = { _, _, _ -> error("Unexpected buffered request") })
        val result = api.searchProgress("Book", "", "", setOf(NativeRequestMedium.EBOOK), true).toList()
        assertEquals(1, result.size)
        assertEquals("Book", result.single().title)
    }

    @Test fun targetBookIsOnlySentForSingleMediaRequest() {
        val candidate = NativeRequestCandidate("Book", targetBookId = 12)
        assertEquals(12, nativeRequestPayload(candidate, setOf(NativeRequestMedium.AUDIOBOOK)).getInt("targetBookId"))
        assertFalse(nativeRequestPayload(candidate, NativeRequestMedium.entries.toSet()).has("targetBookId"))
    }
}
