package com.treypage.tomeward

import android.content.Context
import com.treypage.tomeward.provider.komga.KomgaRepository
import com.treypage.tomeward.provider.kavita.KavitaRepository
import com.treypage.tomeward.provider.grimmory.GrimmoryRepository
import com.treypage.tomeward.core.DownloadModule
import com.treypage.tomeward.provider.tomeward.TomeWardModuleSet

import com.treypage.tomeward.provider.*
import com.treypage.tomeward.epubtts.EpubTtsModuleImpl

class AppGraph private constructor(
    private val dependencies: Dependencies
) {
    private val repository = dependencies.repository
    private val sessionHistoryStore = dependencies.sessionHistoryStore
    val coordinator = dependencies.coordinator

    constructor(context: Context) : this(
        createDependencies(
            context.applicationContext,
            // The Application context is created once, so re-wrap it with the currently selected
            // app locale for coordinator messages shown after an in-app language change.
            AppLocale.wrap(context.applicationContext)
        )
    )

    internal constructor(coordinator: AppCoordinator) : this(
        Dependencies(repository = null, sessionHistoryStore = null, coordinator = coordinator)
    )

    fun configureAudioPlayback(controller: ReadiumAudioPlaybackController) {
        val sessionHistoryStore = sessionHistoryStore ?: return
        val reconfigure: (TomeWardDataSource) -> Unit = { source ->
            val bookOrbitRepository = source as? TomeWardRepository
            coordinator.setAudioPlaybackOpener(
                audioPlaybackOpenerForRepositoryType(source.javaClass) { state, playWhenReady ->
                    controller.restorePersistedSession(state, playWhenReady)
                }
            )
            if (bookOrbitRepository == null) {
                coordinator.setAudioSessionHistoryOpener(null)
                if (source is GrimmoryRepository) {
                    val authenticatedMedia = resolveProviderAuthenticatedMediaModule(source)
                    controller.setStreamingAuthentication(
                        headersProvider = { url -> authenticatedMedia.requestHeaders(url.toString()) },
                        recoverAuthentication = authenticatedMedia::recoverAuthentication
                    )
                    controller.setSessionHistoryStore(
                        store = sessionHistoryStore,
                        serverUrlProvider = source::getServerUrl
                    )
                }
            } else {
                controller.setStreamingAuthentication(
                    headersProvider = { url ->
                        bookOrbitRepository.streamingRequestHeaders(url.toString())
                    },
                    recoverAuthentication = bookOrbitRepository::recoverStreamingAuthentication
                )
                controller.setSessionHistoryStore(
                    store = sessionHistoryStore,
                    serverUrlProvider = bookOrbitRepository::getServerUrl
                )
                coordinator.setAudioPlaybackOpener { state, playWhenReady ->
                    controller.restorePersistedSession(state, playWhenReady)
                }
                coordinator.setAudioSessionHistoryOpener(controller::openFromSessionHistory)
            }
        }
        coordinator.setAudioPlaybackReconfigurer(reconfigure)
        repository?.let(reconfigure)
        coordinator.setAudioPlaybackCloser {
            controller.discardPendingOutboundSession()
            controller.close()
        }
    }

    private data class Dependencies(
        val repository: TomeWardDataSource?,
        val sessionHistoryStore: AudiobookSessionHistoryStore?,
        val coordinator: AppCoordinator
    )

    companion object {
        private fun createDependencies(context: Context, uiContext: Context): Dependencies {
            val serverProfileStore = ServerProfileStore(context)
            val activeProfile = serverProfileStore.active()
            val repository: TomeWardDataSource = when (activeProfile?.providerId) {
                PROVIDER_KOMGA -> KomgaRepository(context)
                PROVIDER_KAVITA -> KavitaRepository(context)
                PROVIDER_GRIMMORY -> GrimmoryRepository(context)
                else -> TomeWardRepository(context)
            }
            val sessionHistoryStore = AudiobookSessionHistoryStore(context)
            val preferencesStore = AppPreferencesStore(context)
            val repositoryResolver = ProviderRepositoryResolver(context)
            val coordinator = AppCoordinator(
                repository,
                releaseChecker = if (BuildConfig.DEBUG) {
                    { null }
                } else {
                    GitHubReleaseChecker()::check
                },
                readIgnoredReleaseTag = preferencesStore::readIgnoredReleaseTag,
                saveIgnoredReleaseTag = preferencesStore::saveIgnoredReleaseTag,
                schedulerOverride = WorkManagerDownloadScheduler(context),
                serverProfileStore = serverProfileStore,
                repositoryResolver = repositoryResolver::resolve,
                readerLifecycleModule = ReaderLifecycleModuleImpl(context),
                downloadModuleResolver = ::resolveProviderDownloadModule,
                localBooksModuleResolver = ::resolveProviderLocalBooksModule,
                readingStatusModuleResolver = ::resolveProviderReadingStatusModule,
                readingProgressModuleResolver = ::resolveProviderReadingProgressModule,
                readingSessionModuleResolver = ::resolveProviderReadingSessionModule,
                annotationModuleResolver = ::resolveProviderAnnotationModule,
                achievementModuleResolver = ::resolveProviderAchievementModule,
                statisticsModuleResolver = ::resolveProviderStatisticsModule
                , smartScopeModuleResolver = ::resolveProviderSmartScopeModule
                , collectionCatalogModuleResolver = ::resolveProviderCollectionCatalogModule
                , authorModuleResolver = ::resolveProviderAuthorModule
                , bookDetailModuleResolver = ::resolveProviderBookDetailModule
                , bookCoverModuleResolver = ::resolveProviderBookCoverModule
                , bookCatalogModuleResolver = ::resolveProviderBookCatalogModule
                , homeShelfModuleResolver = ::resolveProviderHomeShelfModule
                , libraryModuleResolver = ::resolveProviderLibraryModule
                , loginModuleResolver = ::resolveProviderLoginModule
                , serverDetectionModuleResolver = ::resolveProviderServerDetectionModule
                , readerModuleResolver = ::resolveProviderReaderModule
                , seriesCatalogModuleResolver = ::resolveProviderSeriesCatalogModule
                , serverSelectionModuleResolver = ::resolveProviderServerSelectionModule
                , cacheModuleResolver = ::resolveProviderCacheModule
                , featureAvailabilityResolver = ::resolveProviderFeatureAvailability
                , providerSessionModuleResolver = ::resolveProviderSessionModule
                , bookOrbitOidcModuleResolver = ::resolveProviderTomeWardOidcModule
                , uiContext = uiContext
                , savedLoginCredentialsStore = SavedLoginCredentialsStore(context)
            ).also {
                it.setSessionHistoryStore(sessionHistoryStore)
                it.setEpubTtsPlaybackCloser {
                    EpubTtsModuleImpl.stopAndAwait(context)
                }
            }
            return Dependencies(repository, sessionHistoryStore, coordinator)
        }
    }
}

internal fun audioPlaybackOpenerForRepositoryType(
    repositoryType: Class<*>,
    opener: suspend (ReaderState, Boolean) -> Boolean
): (suspend (ReaderState, Boolean) -> Boolean)? {
    val supportsAudiobookPlayback =
        TomeWardRepository::class.java.isAssignableFrom(repositoryType) ||
            GrimmoryRepository::class.java.isAssignableFrom(repositoryType)
    return opener.takeIf { supportsAudiobookPlayback }
}
