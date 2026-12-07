package com.treypage.tomeward.provider

import com.treypage.tomeward.*

import android.content.Context


class ProviderRepositoryResolver(private val context: Context) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun resolve(
        _serverUrl: String,
        providerId: String,
        fallback: TomeWardDataSource
    ): TomeWardDataSource {
        return when (providerId) {



            PROVIDER_TOMEWARD, "bookorbit" -> TomeWardRepository(context)
            else -> fallback
        }
    }
}
