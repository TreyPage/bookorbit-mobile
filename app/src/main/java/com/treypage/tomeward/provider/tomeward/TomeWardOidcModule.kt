package com.treypage.tomeward.provider.bookorbit

import com.treypage.tomeward.BookOrbitDataSource
import com.treypage.tomeward.BookOrbitOidcCallback
import com.treypage.tomeward.BookOrbitOidcProvider
import com.treypage.tomeward.BookOrbitOidcState
import com.treypage.tomeward.BookOrbitOidcTransaction

internal interface BookOrbitOidcModule {
    suspend fun loadProviders(): List<BookOrbitOidcProvider>
    suspend fun requestState(providerSlug: String): BookOrbitOidcState
    suspend fun exchangeCallback(transaction: BookOrbitOidcTransaction, callback: BookOrbitOidcCallback)
}

internal class BookOrbitOidcModuleImpl(
    private val repository: BookOrbitDataSource
) : BookOrbitOidcModule {
    override suspend fun loadProviders(): List<BookOrbitOidcProvider> = repository.loadOidcProviders()

    override suspend fun requestState(providerSlug: String): BookOrbitOidcState =
        repository.requestOidcState(providerSlug)

    override suspend fun exchangeCallback(
        transaction: BookOrbitOidcTransaction,
        callback: BookOrbitOidcCallback
    ) {
        repository.exchangeOidcCallback(transaction, callback)
    }
}
