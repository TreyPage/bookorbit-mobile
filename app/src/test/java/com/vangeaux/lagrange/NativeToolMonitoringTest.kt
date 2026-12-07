package com.vangeaux.lagrange
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeToolMonitoringTest {
    @Test fun verifiesObservedCompletionButNotPauseOrProviderWait() {
        val running = JSONObject("""{"status":"running","processed":1}""")
        assertNotNull(nativeToolCompletion(NativeTool.VERIFICATION, running, JSONObject("""{"status":"idle","processed":2}""")))
        assertNull(nativeToolCompletion(NativeTool.VERIFICATION, running, JSONObject("""{"status":"idle","processed":2,"paused":true}""")))
        assertNull(nativeToolCompletion(NativeTool.VERIFICATION, running, JSONObject("""{"status":"waiting_for_provider","processed":2}""")))
        assertNull(nativeToolCompletion(NativeTool.VERIFICATION, null, JSONObject("""{"status":"idle","processed":2}""")))
    }
    @Test fun staleOrMatchingEvidenceCannotBeConfirmedAsMismatch() {
        assertFalse(nativeCanConfirmReview(JSONObject("""{"status":"match"}""")))
        assertFalse(nativeCanConfirmReview(JSONObject("""{"status":"mismatch","stale":true}""")))
        assertTrue(nativeCanConfirmReview(JSONObject("""{"status":"mismatch","stale":false}""")))
    }
    @Test fun advertisedToolListHonorsMissingFeature() {
        val caps = NativeServerCapabilities("TomeWard","1",setOf("tomeward-chapter-health"),setOf("*"))
        assertEquals(listOf(NativeTool.CHAPTERS), caps.tools)
    }
}
