package com.treypage.tomeward

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeToolPollingTest {
    @Test
    fun `normal mode retains existing polling intervals`() {
        assertEquals(5000L, nativeToolPollInterval(true, false))
        assertEquals(20000L, nativeToolPollInterval(false, false))
    }

    @Test
    fun `low resource mode reduces active and idle polling frequency`() {
        assertEquals(15000L, nativeToolPollInterval(true, true))
        assertEquals(60000L, nativeToolPollInterval(false, true))
    }
}
