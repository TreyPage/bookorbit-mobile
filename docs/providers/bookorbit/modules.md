# TomeWard modules

`tomeward/TomeWardModules.kt` currently composes the provider-neutral module contracts around the existing `TomeWardDataSource`. This is the TomeWard adapter during the incremental repository extraction.

## Composition

`TomeWardModuleSet` receives a `TomeWardDataSource` and exposes a `ProviderModules` value. Each module delegates to the corresponding existing TomeWard operation while preserving the current behavior and persistence paths.

`TomeWardModuleSet` is a provider composition root, not a second core layer. It may contain TomeWard adapters for authentication, server probing, catalog retrieval, parsing, downloads, local-file resolution, and TomeWard synchronization semantics. It must not contain shared reader/player UI, EPUB/PDF/comic rendering, TTS playback, Image Library scanning/extraction/viewing, generic worker orchestration, or provider-neutral cache/session/progress presentation.

Implemented composition includes:

- server selection and selected-library state;
- server reachability and validation;
- username/password session login and session clearing;
- libraries, paginated books, recent books, cached catalogs, refresh, and search;
- Series catalog and Series detail;
- cached Home books;
- Smart Scopes and scoped Series catalogs/details;
- authors and author books;
- book details, cached details, and user ratings;
- book covers and catalog images;
- reader progress, reader state, EPUB image-library preparation, provider-backed reader restoration, and EPUB positions;
- downloads, multipart audiobook download files, and local-copy deletion;
- Local books;
- reading-status mutations and progress queue/synchronization;
- reading sessions and reading attempts;
- annotations and pending annotation mutations;
- achievements and statistics;
- app/offline-cache storage, refresh, cancellation, and clearing.

## Compatibility seam

The module set is an adapter, not yet a complete decomposition of the TomeWard repository. The existing repository remains responsible for the underlying HTTP calls, parsing, caches, download records, workers, and synchronization stores. The module wrappers prevent new callers from depending on the entire broad interface while those responsibilities are extracted.

When extracting another TomeWard capability, keep the provider-specific part in `provider/tomeward/` and expose only the smallest provider-neutral operation required by core. For example, a TomeWard endpoint and response mapper belong in the TomeWard adapter; reader lifecycle, local validation, UI state, retry policy, and shared persistence orchestration belong in core. Do not solve a provider-specific gap by adding a TomeWard branch to `AppCoordinator`, a reader activity, a shared worker, or a core feature implementation.

Active-reader session save/read/clear persistence and EPUB page-position persistence are shared by `ReaderLifecycleModuleImpl` in the main application layer. The TomeWard provider receives the saved session and only prepares provider-dependent reader content.

Do not add Komga or other provider behavior to `TomeWardRepository` or `TomeWardModuleSet`. Provider-specific endpoint behavior belongs in that provider's module implementation.

Do not add new provider-specific operations to `TomeWardDataSource` merely to make a caller convenient. Add or extend a focused contract in `core/ProviderModuleContracts.kt`, implement it in the provider module sets, and retain a legacy repository fallback only while the production caller is being migrated.

The coordinator, in-process scheduler, and WorkManager worker now resolve the selected provider's `DownloadModule` for audiobook-file expansion, physical transfers, and local-copy deletion. Queue persistence, progress callbacks, retry policy, and cancellation remain shared application behavior.

The coordinator resolves TomeWard local downloads through `LocalBooksModule`; Local Books presentation is shared UI behavior.

TomeWard reading-status mutations are routed through `ReadingStatusModule`; the coordinator retains shared UI projection and pending-progress cleanup.

TomeWard reading-progress queueing and synchronization are routed through `ReadingProgressModule`, including progress emitted by EPUB TTS playback and background synchronization.

TomeWard reading-session history and event synchronization are routed through `ReadingSessionModule`, including reader activity reporting and the background sync worker.

TomeWard annotation loading, EPUB reader mutations, trash/restore/purge actions, and background mutation synchronization are routed through `AnnotationModule`.

TomeWard exposes `AchievementModule` and shows the Achievements destination when that provider is active.
TomeWard also exposes `StatisticsModule` and shows the Statistics destination when that provider is active.
TomeWard exposes `SmartScopeModule` for Smart Scope loading and scoped Series navigation.
TomeWard exposes `AuthorModule` for author catalogs and author-book navigation.
TomeWard exposes `BookDetailModule` for detail loading, cached detail loading, and user-rating mutations.
TomeWard exposes `BookCoverModule` for book covers and catalog images.
TomeWard exposes `BookCatalogModule` and `HomeShelfModule` for library catalogs, recent sections, search, and cached Home books.
TomeWard exposes `LibraryModule` for library discovery.
TomeWard exposes provider adapters for `LoginModule` and `ServerDetectionModule`, preserving its existing authentication and server-probing behavior.

TomeWard-specific authenticated media headers, profile-session persistence, OIDC/SSO exchange, and background-cache availability are provider concerns. They are exposed through focused provider capabilities where core needs them; the core reader, player, coordinator, and workers must not import TomeWard endpoint or authentication details.

## Provider behavior

TomeWard supports the existing tomeward feature surface, including TomeWard username/password authentication, server-hosted sign-in and OIDC flows, catalog browsing, readers, downloads, progress, sessions, annotations, achievements, statistics, and offline cache operations where the underlying implementation provides them.

The active server profile selects the TomeWard adapter when its provider ID is `tomeward`. Credentials and sessions are not stored in `ServerProfile` records.

## Future extraction

The next extraction steps should move coordinator call sites from the broad repository to focused modules, then reduce the compatibility surface. Each step should preserve TomeWard behavior and add tests at the module boundary before removing a legacy method.
