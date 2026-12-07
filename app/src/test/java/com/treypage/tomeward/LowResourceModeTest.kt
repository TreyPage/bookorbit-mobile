package com.treypage.tomeward

import org.junit.Assert.*
import org.junit.Test

class LowResourceModeTest {
    @Test fun lowResourceLimitsPreviewsAndCoverResolution() {
        assertEquals(4, homePreviewLimit(true))
        assertEquals(8, homePreviewLimit(false))
        assertEquals(128, resourceCoverWidth(true))
        assertEquals(192, resourceCoverHeight(true))
        assertNotEquals(resourceCoverCacheKey("cover", true), resourceCoverCacheKey("cover", false))
    }
    @Test fun disablesSpeculativeRefreshWithoutChangingStoredPreference() {
        val original = AppPreferences(backgroundRefreshNetworkPolicy = BackgroundRefreshNetworkPolicy.WIFI_ONLY)
        val low = original.copy(lowResourceMode = true)
        assertEquals(BackgroundRefreshNetworkPolicy.DISABLED, low.effectiveBackgroundRefreshPolicy())
        assertEquals(BackgroundRefreshNetworkPolicy.WIFI_ONLY, low.backgroundRefreshNetworkPolicy)
        assertEquals(BackgroundRefreshNetworkPolicy.WIFI_ONLY, low.copy(lowResourceMode = false).effectiveBackgroundRefreshPolicy())
    }
}
