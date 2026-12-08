package com.treypage.tomeward

/** Keep manual refresh available while reducing speculative network work in low-resource mode. */
internal fun nativeToolPollInterval(running: Boolean, lowResource: Boolean): Long =
    when {
        lowResource && running -> 15000L
        lowResource -> 60000L
        running -> 5000L
        else -> 20000L
    }
