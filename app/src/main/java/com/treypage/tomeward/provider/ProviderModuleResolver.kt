package com.treypage.tomeward.provider

import com.treypage.tomeward.*

import android.content.Context
import com.treypage.tomeward.provider.tomeward.TomeWardModuleSet
import com.treypage.tomeward.provider.tomeward.TomeWardOidcModule
import com.treypage.tomeward.provider.tomeward.TomeWardOidcModuleImpl

import com.treypage.tomeward.core.AchievementModule
import com.treypage.tomeward.core.AnnotationModule
import com.treypage.tomeward.core.EpubBookmarkModule
import com.treypage.tomeward.core.DownloadModule
import com.treypage.tomeward.core.LocalBooksModule
import com.treypage.tomeward.core.ReadingProgressModule
import com.treypage.tomeward.core.ReadingSessionModule
import com.treypage.tomeward.core.ReadingStatusModule
import com.treypage.tomeward.core.StatisticsModule
import com.treypage.tomeward.core.SmartScopeModule
import com.treypage.tomeward.core.CollectionCatalogModule
import com.treypage.tomeward.core.AuthorModule
import com.treypage.tomeward.core.BookDetailModule
import com.treypage.tomeward.core.BookCoverModule
import com.treypage.tomeward.core.BookCatalogModule
import com.treypage.tomeward.core.ReaderModule
import com.treypage.tomeward.core.SeriesCatalogModule
import com.treypage.tomeward.core.ActiveReaderSession
import com.treypage.tomeward.core.HomeShelfModule
import com.treypage.tomeward.core.LibraryModule
import com.treypage.tomeward.core.LoginModule
import com.treypage.tomeward.core.ServerDetectionModule
import com.treypage.tomeward.core.ServerSelectionModule
import com.treypage.tomeward.core.CacheModule
import com.treypage.tomeward.core.ProviderFeatureAvailability
import com.treypage.tomeward.core.AuthenticatedMediaModule
import com.treypage.tomeward.core.BackgroundCacheModule
import com.treypage.tomeward.core.ProviderSessionModule

internal fun resolveProviderDownloadModule(repository: TomeWardDataSource): DownloadModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.downloads
    }

internal fun resolveProviderRepository(context: Context, serverUrl: String): TomeWardDataSource {
    val profiles = ServerProfileStore(context)
    val profile = profiles.active()?.takeIf { serverUrlsMatch(it.serverUrl, serverUrl) }
        ?: profiles.readAll().firstOrNull { serverUrlsMatch(it.serverUrl, serverUrl) }
    return when (profile?.providerId) {



        else -> TomeWardRepository(context)
    }
}

internal fun resolveProviderLocalBooksModule(repository: TomeWardDataSource): LocalBooksModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.localBooks
    }

internal fun resolveProviderReadingStatusModule(repository: TomeWardDataSource): ReadingStatusModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.readingStatus
    }

internal fun resolveProviderReadingProgressModule(repository: TomeWardDataSource): ReadingProgressModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.readingProgress
    }

internal fun resolveProviderReadingSessionModule(repository: TomeWardDataSource): ReadingSessionModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.readingSessions
    }

internal fun resolveProviderAnnotationModule(repository: TomeWardDataSource): AnnotationModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.annotations
    }

internal fun resolveProviderEpubBookmarkModule(repository: TomeWardDataSource): EpubBookmarkModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.epubBookmarks
    }

internal fun resolveProviderAchievementModule(repository: TomeWardDataSource): AchievementModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.achievements
    }

internal fun resolveProviderStatisticsModule(repository: TomeWardDataSource): StatisticsModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.statistics
    }

internal fun resolveProviderSmartScopeModule(repository: TomeWardDataSource): SmartScopeModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.smartScopes
    }

internal fun resolveProviderCollectionCatalogModule(repository: TomeWardDataSource): CollectionCatalogModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).collections
    }

internal fun resolveProviderAuthorModule(repository: TomeWardDataSource): AuthorModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.authors
    }

internal fun resolveProviderBookDetailModule(repository: TomeWardDataSource): BookDetailModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.bookDetail
    }

internal fun resolveProviderBookCoverModule(repository: TomeWardDataSource): BookCoverModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.covers
    }

internal fun resolveProviderBookCatalogModule(repository: TomeWardDataSource): BookCatalogModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.bookCatalog
    }

internal fun resolveProviderSeriesCatalogModule(repository: TomeWardDataSource): SeriesCatalogModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.seriesCatalog
    }

internal fun resolveProviderReaderModule(repository: TomeWardDataSource): ReaderModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.reader
    }

internal fun resolveProviderHomeShelfModule(repository: TomeWardDataSource): HomeShelfModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.home
    }

internal fun resolveProviderLibraryModule(repository: TomeWardDataSource): LibraryModule =
    when (repository) {



        else -> TomeWardModuleSet(repository).modules.libraries
    }

internal fun resolveProviderLoginModule(repository: TomeWardDataSource): LoginModule =
    when (repository) {



        else -> object : LoginModule {
        override suspend fun getSessionState() = repository.getSessionState()
        override suspend fun login(username: String, password: String) = repository.login(username, password)
        override suspend fun clearSession() = repository.clearSession()
        }
    }

internal fun resolveProviderServerDetectionModule(repository: TomeWardDataSource): ServerDetectionModule =
    when (repository) {



        else -> object : ServerDetectionModule {
        override suspend fun canReachServer(serverUrl: String) = repository.canReachServer(serverUrl)
        override suspend fun checkServer(serverUrl: String) = repository.checkServer(serverUrl)
        }
    }

internal fun resolveProviderServerSelectionModule(repository: TomeWardDataSource): ServerSelectionModule =
    when (repository) {



        else -> object : ServerSelectionModule {
        override suspend fun getServerUrl() = repository.getServerUrl()
        override suspend fun setServerUrl(serverUrl: String) = repository.setServerUrl(serverUrl)
        override suspend fun clearServer() = repository.clearServer()
        override suspend fun getSelectedLibraryId() = repository.getSelectedLibraryId()
        override suspend fun setSelectedLibraryId(libraryId: String) = repository.setSelectedLibraryId(libraryId)
        }
    }

internal fun resolveProviderCacheModule(repository: TomeWardDataSource): CacheModule =
    when (repository) {



        else -> object : CacheModule {
        override val offlineCacheAvailable: Boolean = true
        override suspend fun loadCachedBrowserState() = repository.loadCachedBrowserState()
        override suspend fun loadStorageUsage() = repository.loadStorageUsage()
        override suspend fun clearAppCache() = repository.clearAppCache()
        override suspend fun loadOfflineCacheStatus() = repository.loadOfflineCacheStatus()
        override suspend fun startOfflineCacheUpdate() = repository.startOfflineCacheUpdate()
        override suspend fun cancelOfflineCacheUpdate() = repository.cancelOfflineCacheUpdate()
        override suspend fun clearOfflineCache() = repository.clearOfflineCache()
        override suspend fun reconfigureBackgroundRefresh() = repository.reconfigureBackgroundRefresh()
        }
    }

internal fun resolveProviderFeatureAvailability(repository: TomeWardDataSource): ProviderFeatureAvailability =
    when (repository) {



        else -> ProviderFeatureAvailability()
    }

internal fun resolveProviderSessionModule(repository: TomeWardDataSource): ProviderSessionModule =
    when (repository) {



        else -> object : ProviderSessionModule {
        override suspend fun saveCurrentProfileSession(): Boolean =
            (repository as? ProfileSessionAware)?.let { it.saveCurrentProfileSession(); true } ?: false

        override suspend fun restoreCurrentProfileSession(): Boolean =
            (repository as? ProfileSessionAware)?.restoreCurrentProfileSession() == true
        }
    }

internal fun resolveProviderTomeWardOidcModule(repository: TomeWardDataSource): TomeWardOidcModule? =
    if (repository is TomeWardRepository) TomeWardOidcModuleImpl(repository) else null

internal fun resolveProviderAuthenticatedMediaModule(repository: TomeWardDataSource): AuthenticatedMediaModule =
    when (repository) {



        else -> object : AuthenticatedMediaModule {
        override suspend fun requestHeaders(url: String): Map<String, String> = when (repository) {
            is TomeWardRepository -> repository.streamingRequestHeaders(url)

            else -> emptyMap()
        }

        override suspend fun recoverAuthentication(): Boolean = when (repository) {
            is TomeWardRepository -> repository.recoverStreamingAuthentication()

            else -> false
        }
        }
    }

internal fun resolveProviderBackgroundCacheModule(repository: TomeWardDataSource): BackgroundCacheModule =
    when (repository) {



        else -> object : BackgroundCacheModule {
        override val isAvailable: Boolean = repository is TomeWardRepository

        override suspend fun warmCoverCacheBatch(
            expectedServerUrl: String,
            libraryId: String,
            startIndex: Int,
            maxDownloads: Int
        ): Int? = (repository as? TomeWardRepository)?.warmCoverCacheBatch(
            expectedServerUrl, libraryId, startIndex, maxDownloads
        )

        override suspend fun warmOfflineCacheBatch(
            expectedServerUrl: String,
            libraryId: String,
            startIndex: Int,
            maxItems: Int,
            includeDetails: Boolean,
            includeCovers: Boolean
        ): OfflineCacheBatchResult? = (repository as? TomeWardRepository)?.warmOfflineCacheBatch(
            expectedServerUrl, libraryId, startIndex, maxItems, includeDetails, includeCovers
        )
        }
    }

internal fun activeProviderRepository(context: Context): TomeWardDataSource {
    val profile = ServerProfileStore(context).active()
    return profile?.serverUrl?.let { resolveProviderRepository(context, it) } ?: TomeWardRepository(context)
}

internal fun resolveActiveProviderReadingProgressModule(context: Context): ReadingProgressModule = resolveProviderReadingProgressModule(activeProviderRepository(context))
internal fun resolveActiveProviderReadingSessionModule(context: Context): ReadingSessionModule = resolveProviderReadingSessionModule(activeProviderRepository(context))
internal fun resolveActiveProviderAnnotationModule(context: Context): AnnotationModule = resolveProviderAnnotationModule(activeProviderRepository(context))
internal suspend fun resolveActiveProviderAuthenticatedMediaModule(context: Context): AuthenticatedMediaModule =
    resolveProviderAuthenticatedMediaModule(activeProviderRepository(context))
