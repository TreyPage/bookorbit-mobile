package com.treypage.tomeward

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeServerCapabilitiesTest {
    @Test fun superuserHasAllNativeToolsAndPairs() {
        val info = JSONObject("""{"productName":"TomeWard","features":["book-request-pairs","metadata-search-results-per-provider"]}""")
        val caps = NativeServerCapabilities.parse(info, JSONObject("""{"permissions":["*"]}"""))
        assertEquals("TomeWard", caps.productName)
        assertTrue(caps.requestAccess)
        assertTrue(caps.pairRequests)
        assertTrue(caps.boundedSearch)
        assertEquals(NativeTool.entries.toList(), caps.tools)
    }
    @Test fun requesterCannotStartAdminToolsAndOlderServerUsesSingleRequests() {
        val caps = NativeServerCapabilities.parse(JSONObject(), JSONObject("""{"permissions":["book_request_access"]}"""))
        assertTrue(caps.requestAccess)
        assertFalse(caps.pairRequests)
        assertFalse(caps.verificationControls)
        assertTrue(caps.tools.isEmpty())
        assertFalse(nativeMetadataSearchPath("Book", "", "", setOf(NativeRequestMedium.EBOOK), false).contains("resultsPerProvider"))
    }
    @Test fun metadataEditorCanReviewButCannotStartVerificationBatch() {
        val caps = NativeServerCapabilities.parse(JSONObject(), JSONObject("""{"permissions":["library_edit_metadata"]}"""))
        assertTrue(caps.verificationEdit)
        assertFalse(caps.verificationControls)
        assertTrue(NativeTool.VERIFICATION in caps.tools)
        assertTrue(NativeTool.CHAPTERS in caps.tools)
        assertFalse(NativeTool.INTEGRITY in caps.tools)
    }
}
