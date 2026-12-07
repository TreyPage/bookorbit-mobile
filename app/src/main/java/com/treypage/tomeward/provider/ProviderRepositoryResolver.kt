package com.treypage.tomeward.provider

import com.treypage.tomeward.*

import android.content.Context
import com.treypage.tomeward.PROVIDER_KAVITA
import com.treypage.tomeward.provider.komga.KomgaRepository
import com.treypage.tomeward.provider.kavita.KavitaRepository
import com.treypage.tomeward.provider.grimmory.GrimmoryRepository


class ProviderRepositoryResolver(private val context: Context) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun resolve(
        _serverUrl: String,
        providerId: String,
        fallback: BookOrbitDataSource
    ): BookOrbitDataSource {
        return when (providerId) {
            PROVIDER_KOMGA -> KomgaRepository(context)
            PROVIDER_KAVITA -> KavitaRepository(context)
            PROVIDER_GRIMMORY -> GrimmoryRepository(context)
            PROVIDER_TOMEWARD, PROVIDER_BOOKORBIT -> BookOrbitRepository(context)
            else -> fallback
        }
    }
}
