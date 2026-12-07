package com.treypage.tomeward.provider.grimmory

import com.treypage.tomeward.UserFacingException
import com.treypage.tomeward.UserFacingReason
import com.treypage.tomeward.core.ProviderFeatureAvailability

internal fun grimmoryFeatureAvailability() = ProviderFeatureAvailability(
    serverHostedSignIn = false,
    libraryBookCatalog = true,
    seriesCatalog = false,
    achievements = false,
    statistics = false,
    smartScopes = false,
    collections = false,
    authors = false,
    userRating = false,
    extendedReadingStatuses = true,
    readingStatusOptions = listOf(
        com.treypage.tomeward.BookReadStatus.UNREAD,
        com.treypage.tomeward.BookReadStatus.READING,
        com.treypage.tomeward.BookReadStatus.REREADING,
        com.treypage.tomeward.BookReadStatus.READ,
        com.treypage.tomeward.BookReadStatus.ABANDONED
    )
)

internal fun grimmoryUnavailable(feature: String): Nothing = throw UserFacingException(
    "$feature is not available in this Grimmory integration yet.",
    UserFacingReason.CAPABILITY_UNAVAILABLE
)
