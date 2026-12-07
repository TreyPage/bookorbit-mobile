package com.treypage.tomeward.provider.tomeward

import com.treypage.tomeward.TomeWardDataSource
import com.treypage.tomeward.TomeWardOidcCallback
import com.treypage.tomeward.TomeWardOidcProvider
import com.treypage.tomeward.TomeWardOidcState
import com.treypage.tomeward.TomeWardOidcTransaction

internal interface TomeWardOidcModule {
    suspend fun loadProviders(): List<TomeWardOidcProvider>
    suspend fun requestState(providerSlug: String): TomeWardOidcState
    suspend fun exchangeCallback(transaction: TomeWardOidcTransaction, callback: TomeWardOidcCallback)
}

internal class TomeWardOidcModuleImpl(
    private val repository: TomeWardDataSource
) : TomeWardOidcModule {
    override suspend fun loadProviders(): List<TomeWardOidcProvider> = repository.loadOidcProviders()

    override suspend fun requestState(providerSlug: String): TomeWardOidcState =
        repository.requestOidcState(providerSlug)

    override suspend fun exchangeCallback(
        transaction: TomeWardOidcTransaction,
        callback: TomeWardOidcCallback
    ) {
        repository.exchangeOidcCallback(transaction, callback)
    }
}
