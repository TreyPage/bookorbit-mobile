package com.vangeaux.lagrange

import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalLowResourceMode = staticCompositionLocalOf { false }

internal fun homePreviewLimit(lowResource: Boolean): Int = if (lowResource) 4 else 8
internal fun resourceCoverWidth(lowResource: Boolean): Int = if (lowResource) 128 else 256
internal fun resourceCoverHeight(lowResource: Boolean): Int = if (lowResource) 192 else 384
internal fun resourceCoverCacheKey(key: String, lowResource: Boolean): String =
    if (lowResource) "$key#low-resource" else key

internal fun AppPreferences.effectiveBackgroundRefreshPolicy(): BackgroundRefreshNetworkPolicy =
    if (lowResourceMode) BackgroundRefreshNetworkPolicy.DISABLED else backgroundRefreshNetworkPolicy
