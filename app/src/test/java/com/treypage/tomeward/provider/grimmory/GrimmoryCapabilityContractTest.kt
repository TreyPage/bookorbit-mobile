package com.treypage.tomeward.provider.grimmory

import com.treypage.tomeward.UserFacingException
import com.treypage.tomeward.UserFacingReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrimmoryCapabilityContractTest {
    @Test
    fun statusOptionsExposeOnlyMappedGrimmoryStatuses() {
        val features = grimmoryFeatureAvailability()

        assertFalse(features.userRating)
        assertTrue(features.extendedReadingStatuses)
        assertEquals(
            listOf(
                com.treypage.tomeward.BookReadStatus.UNREAD,
                com.treypage.tomeward.BookReadStatus.READING,
                com.treypage.tomeward.BookReadStatus.REREADING,
                com.treypage.tomeward.BookReadStatus.READ,
                com.treypage.tomeward.BookReadStatus.ABANDONED
            ),
            features.readingStatusOptions
        )
    }

    @Test
    fun unsupportedProviderActionFailsWithUnavailableReason() {
        val error = runCatching { grimmoryUnavailable("Author browsing") }.exceptionOrNull()

        assertTrue(error is UserFacingException)
        assertEquals(UserFacingReason.CAPABILITY_UNAVAILABLE, (error as UserFacingException).reason)
    }
}
