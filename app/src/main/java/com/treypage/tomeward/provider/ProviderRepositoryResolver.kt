package com.treypage.tomeward.provider

import com.treypage.tomeward.*

import android.content.Context
import com.treypage.tomeward.PROVIDER_KAVITA


class ProviderRepositoryResolver(private val context: Context) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun resolve(
        _serverUrl: String,
        providerId: String,
        fallback: TomeWardDataSource
    ): TomeWardDataSource {
        return when (providerId) {



            PROVIDER_TOMEWARD, PROVIDER_BOOKORBIT -> TomeWardRepository(context)
            else -> fallback
        }
    }
}
