# Tomeward Mobile

**Your library. Under your control.**

An offline-first native Android reader and audiobook player, forked from [Lagrange Reader](https://github.com/van-geaux/lagrange-reader) and developed as the mobile companion to the planned Tomeward server. Existing BookOrbit, Komga, Kavita and Grimmory provider support is retained. Tomeward-specific server management is planned, not implemented.

[![License: GPLv3](https://img.shields.io/badge/license-GPLv3-blue)](LICENSE)
[![Build](https://img.shields.io/github/actions/workflow/status/TreyPage/tomeward-mobile/android-debug.yml?branch=main&label=build)](https://github.com/TreyPage/tomeward-mobile/actions/workflows/android-debug.yml)

This is an unofficial modified version of Lagrange Reader, not an official Lagrange or BookOrbit release. Original copyright and license notices are retained. Screenshots and detailed provider documentation below originate from the upstream project and may show its branding. Report fork-specific issues in the [Tomeward Mobile issue tracker](https://github.com/TreyPage/tomeward-mobile/issues).

## Screenshots

The following screenshots show the main reading and library experience. More screenshots are available below.


![home, reader, and audiobook player](screenshots/03-05-09-combined.jpg)
<!-- <p align="center">
  <img src="screenshots/03-home-screen.jpg" alt="Tomeward Mobile home screen" width="220">
  <img src="screenshots/05-reader-options.jpg" alt="Reader options" width="220">
  <img src="screenshots/09-audiobook-player.jpg" alt="Audiobook player" width="220">
</p> -->

<details>
<summary>More screenshots</summary>

![server, detail, option, achievement](screenshots/01-04-06-07-combined.jpg)
![download, player, read along, big](screenshots/08-09-10-12-combined.jpg)
<!-- <p align="center">
  <img src="screenshots/01-server-input.jpg" alt="Image 1" width="200">
  <img src="screenshots/02-login-screen.jpg" alt="Image 2" width="200">
  <img src="screenshots/04-book-detail.jpg" alt="Image 3" width="200">
  <img src="screenshots/08-download-local.jpg" alt="Image 4" width="200">
</p>

<p align="center">
  <img src="screenshots/06-app-options.jpg" alt="Image 5" width="200">
  <img src="screenshots/07-achievements.jpg" alt="Image 6" width="200">
  <img src="screenshots/10-audiobook-read-along.jpg" alt="Image 7" width="200">
  <img src="screenshots/11-light-mode-library.jpg" alt="Image 7" width="200">
</p> -->

</details>

## Who this is for

Use Tomeward Mobile if you have:

- access to a BookOrbit, Komga, or Kavita server and an account on that server;
- an Android phone or tablet running Android 8.0 (API 26) or newer;
- books, comics, PDFs, or audiobooks that you want available away from the server.

Tomeward Mobile is not a standalone ebook reader and does not provide a BookOrbit, Komga, or Kavita server. If you do not already have server access, start with the [BookOrbit project](https://github.com/BookOrbit), [Komga](https://komga.org/), or [Kavita](https://www.kavitareader.com/).

## Get started

1. Install a debug APK from a successful [Tomeward Mobile CI run](https://github.com/TreyPage/tomeward-mobile/actions/workflows/android-debug.yml). Independent signed releases are not yet available.
2. Open the app and choose BookOrbit, Komga, or Kavita, then enter your server URL. Prefer HTTPS, especially outside your home network.
3. Sign in with the account provided by your server administrator.
4. Browse your libraries, open a book, or download content from Book Detail for offline use.

The current sign-in flow supports BookOrbit username/password and server-hosted OIDC sign-in in a WebView, Komga Basic Auth and server-hosted OAuth2/OIDC sign-in in a WebView, and Kavita username/password plus server-hosted OIDC sign-in in a WebView. Native OIDC/AppAuth is not implemented. See [BookOrbit OIDC / SSO Authentication](docs/providers/bookorbit/oidc-authentication.md), [Komga integration](docs/providers/komga/integration.md), and [Kavita integration](docs/providers/kavita/integration.md).

## How the client works

Tomeward Mobile is a standalone native Android client, not a wrapper around any provider's web interface. It has its own Compose browsing experience, Room-backed local catalog and caches, durable offline downloads, background synchronization, Readium-based publication readers, and persistent Media3 audiobook playback. The configured provider supplies authenticated server and library data; Tomeward Mobile owns the Android interface, local state, reading, listening, and offline behavior.

The important boundary is simple: the configured provider stays authoritative, while Tomeward Mobile maintains useful local state so reading and listening can continue through unreliable connectivity. This also means Tomeward Mobile does not attempt to replace any provider's administration, integrations, or web interface.

## Features

- **Offline-first library:** browse cached books and reopen downloaded EPUB, PDF, CBZ, and supported audiobook files without a connection.
- **Two-way sync:** send supported local reading/listening progress to the configured provider, receive supported server-side progress and status changes, and replay queued offline progress after reconnecting.
- **EPUB reading:** paginated chapters, themes, text size, independent margins, chapter/page navigation, exact resume, keep-awake mode, per-library font selection through grouped normal/accessibility menus, one imported custom `.ttf`/`.otf` font, read-along narration for local EPUB 3 media overlays, and service-owned Android text to speech with sentence highlighting, preset or custom 0.5×–2× speed and pitch, optional speed-scaled punctuation pauses, uninterrupted rotation/screen-lock playback, media controls, background progress persistence, and separate **Listen from here**/**Keep listening** actions.
- **EPUB bookmarks:** BookOrbit CFI bookmarks support list/add/open/edit/delete; Kavita PToC text bookmarks support list/add/open/delete with structural location mapping and no title/note editing. Komga does not expose this capability.
- **PDF and comic reading:** Readium-powered PDF and image readers with fullscreen controls, page navigation, Preview isolation, and CBZ/online CBR support.
- **Audiobook playback:** compact and full players with seeking, chapter selection, previous/next chapter controls, playback speed, sleep timer, resume, responsive portrait/landscape layouts, session history, read-along support, and optional pausing/resuming when Android reports competing audio focus (enabled by default).
- **Library discovery:** Home, libraries, series, authors, search, achievements, local books, filters, sorting, and series navigation.
- **Reliable offline downloads:** progress, cancellation, retry/update flows, cache validation, and safe local replacement. Independent release updates are planned; do not use the inherited upstream updater to install Lagrange APKs over this fork.
- **Personalized controls:** five app themes, reader themes, orientation lock, reduce motion, cellular download policy, cache management, and background-network controls.

## Supported formats

| Format | Online | Offline | Notes |
| --- | :---: | :---: | --- |
| EPUB / KEPUB | Yes | Yes | Full paginated reader with themes, margins, chapters, resume, publisher narration, and foreground-service Android text to speech that continues through rotation and screen lock. |
| PDF | Yes | Yes | Readium PDF reader with page navigation and resume. |
| CBZ | Yes | Yes | Image-based comic reader. |
| CBR / CB7 | Yes | Yes | Online page extraction is supported; offline reading uses client-side RAR4/RAR5/7z extraction into a cached CBZ. User-confirmed offline opening works. |
| Audiobooks supported by BookOrbit | Yes | Yes | Readium audio playback with chapters, speed control, seeking, and resume. |

The following ebook formats are intentionally not supported at this time: MOBI, AZW, AZW3, and FB2. Conversion may be considered later. Audiobook and unusual comic files still benefit from broader device testing.

## Supported providers

The inherited upstream implementation supports BookOrbit, Komga, Kavita, and Grimmory. Each provider has different capabilities, authentication methods, and offline behavior. See the provider documentation for details:

- [BookOrbit](docs/providers/bookorbit/)
- [Komga](docs/providers/komga/)
- [Kavita](docs/providers/kavita/)
- [Grimmory](docs/providers/grimmory/)

Grimmory is included as a native `/api/v1` provider. Some live validation remains incomplete: successful refresh-token rotation and authenticated status/progress read-after-write have not yet been verified. See the [integration status](docs/providers/grimmory/integration.md).

Provider-specific validation is tracked in the [provider function matrix](docs/provider-checklists/module-function-matrix.md).

## Sync accuracy by format

| Format | What syncs | Accuracy notes |
| --- | --- | --- |
| EPUB / KEPUB | Overall `percentage`, plus a one-based chapter/page fallback | Server `percentage` is generally an accurate overall-progress signal, but the exact in-chapter/on-screen location is approximate since exact Readium `Locator`/CFI is not uploaded. Same-device resume from the local Readium `Locator` is usually exact. |
| PDF | Page-index progress | Synchronizes the current page index; subject to queue/throttle and network delay, so it does not guarantee pixel- or viewport-exact cross-device resume. |
| CBZ | Page-index progress | Same page-index synchronization and delay characteristics as PDF. |
| CBR / CB7 | Page-index progress | Same page-index synchronization and delay characteristics as PDF; offline reading uses client-side extraction into a cached CBZ. |
| Audiobooks | Periodic position/percentage snapshots | Position is sampled locally and queued/throttled before upload, so server-side progress reflects a periodic snapshot rather than an exact wall-clock playback timestamp. |
| Unsupported formats (MOBI, AZW, AZW3, FB2) | Nothing | No reader or progress sync is available for these formats. |

Progress uploads are queued and throttled rather than sent immediately, and can be delayed by connectivity; a clean reader/player close attempts a best-effort flush of the pending queue but is not guaranteed to complete before the app fully closes offline.

For BookOrbit, Currently Reading uses locally recorded reading-activity ordering values for books read on this device to keep shelf order stable after refreshes, restarts, and switching between server profiles. A local read is ordered ahead of activity already visible on the shelf even if the device clock is behind. Equal timestamps retain the previously established order; both activity and tie order are isolated by profile and authenticated account. When available, the catalog's explicit `lastReadAt` takes precedence over progress or status update times.

BookOrbit's existing progress-write response does not identify the resulting last-read value, so the app cannot safely treat a refresh as an acknowledgment. For Currently Reading books, it uses the catalog's explicit last-read value or reads the server's file progress records. When that value is at least one minute newer than the stored local ordering value and no progress is pending, it updates the ordering value; this heuristic is not an acknowledgment and cannot account for clock skew greater than one minute or distinguish a delayed local write from a remote read. If the server omits or cannot provide last-read activity, the local value is retained. Server progress and reading status still sync independently. Explicit local status changes, progress resets, and signing out clear the affected local ordering values.

## Server reading sessions

Tomeward Mobile separately records active reading/listening intervals through BookOrbit's file-scoped `POST /api/v1/books/files/{fileId}/sessions` endpoint. Sessions are authenticated, stored in a durable offline queue, retried in the background, and deduplicated with a stable session ID. The server source is `web`, which BookOrbit reports in its native `BookOrbit` source bucket.

| Format | Session starts | Pause/close behavior | Progress and timing |
| --- | --- | --- | --- |
| EPUB / KEPUB | When usable publication content opens | Ordinary backgrounding pauses the interval unless foreground TTS is actively reading; pausing TTS or closing the reader finalizes it | Percentage/chapter fallback; visible reading plus active foreground-service TTS time |
| PDF | When usable pages open | Same pause/resume and close behavior as EPUB | Page-based percentage; active foreground time only |
| CBZ / CBR / CB7 | When usable comic pages open | Same pause/resume and close behavior as EPUB | Page-based percentage; CBR/CB7 may be normalized to a cached CBZ locally, while the original BookOrbit file ID is retained |
| Audiobooks | When actual playback begins | Tapping pause finalizes the active listening interval; play starts a new interval; player close also finalizes it | Wall-clock active listening duration and periodic position/percentage; playback speed does not multiply session duration |

Preview sessions are excluded. Sessions shorter than 10 seconds are discarded by the client. Paused, background, and idle time is not counted. Server sessions support analytics and reading history; exact local audiobook seeking remains backed by Tomeward Mobile's local session history.

## Privacy, telemetry, and data

Tomeward Mobile does not include behavioral telemetry, advertising tracking, an analytics SDK, or a remote crash-reporting service. It does not collect usage events or device identifiers for the Tomeward Mobile project.

The app does send functional requests to the provider server that you configure. Depending on the provider and features you use, this includes authentication, library and book metadata, cover and media requests, reading/listening progress, reading-status changes, personal ratings, Statistics requests, and server reading-history requests. These requests are required for the app to browse, synchronize, read, listen, and recover progress.

Tomeward Mobile stores app data locally in its private Android sandbox, including session cookies, cached catalog data, downloaded files, reader state, queued progress, preferences, and exact local audiobook session history. Exact local audiobook session-history events are not uploaded by Tomeward Mobile; a server-history view only reads analytics records already stored by providers that expose that capability.

The configured provider may retain or log normal server-side request information such as account activity, request timestamps, and network metadata. That server-side retention is controlled by the provider and its administrator, not by Tomeward Mobile. Use HTTPS for the configured server; cleartext HTTP can expose credentials, session tokens, metadata, progress, and content on the network. See [`docs/privacy.md`](docs/privacy.md) for more details.

## Android permissions

Tomeward Mobile uses Android's Storage Access Framework when you choose a download folder. The system folder picker grants read/write access to that selected tree, and Tomeward Mobile persists the grant for later downloads. On Android 8.0–9 (API 26–28), the app also declares the legacy shared-storage permission needed by direct file-export features, but selected-folder downloads continue to use the user-approved folder grant rather than broad filesystem access.

Tomeward Mobile requests only the permissions needed for networking, media playback, playback notifications, and the legacy direct-export path:

| Permission | Why it is requested |
| --- | --- |
| `INTERNET` | Connect to the configured provider server for authentication, catalog data, content, synchronization, and media playback. |
| `ACCESS_NETWORK_STATE` | Detect whether a network is available and apply the app's online/offline and background-network behavior. |
| `FOREGROUND_SERVICE` | Keep audiobook playback running in a foreground service when the app is backgrounded. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Declare that the foreground service is used for media playback under current Android rules. |
| `POST_NOTIFICATIONS` | Show audiobook playback controls and other user-visible notifications on Android versions that require notification permission. |
| `WRITE_EXTERNAL_STORAGE` (API 26–28) | Save exported cover images on older Android versions when the user explicitly starts a direct file export. It is not used as the permission mechanism for a selected download folder. |

The app does not request location, contacts, camera, microphone, phone, SMS, `MANAGE_EXTERNAL_STORAGE`, all-files access, or advertising-ID permissions.

## Roadmap

Remaining follow-up work includes but is not limited to:

- Support for additional book formats; MOBI, AZW, AZW3, and FB2 remain unsupported.
- Implemented the explicit BookOrbit OIDC WebView flow and retained the generic Open server sign-in fallback. Real-provider/device validation remains required; native AppAuth is separate follow-up work.
- Broader bulk actions for Local books beyond the implemented multi-select `Delete local` flow.

More details are in the [Roadmap](docs/roadmap.md)

## Building manually

### Requirements

- Windows, macOS, or Linux with a current Android Studio installation.
- JDK 17.
- Android SDK with API 36 installed.
- An Android device or emulator running API 26 or newer for manual testing.

Clone the repository, open it in Android Studio, and let it use the included Gradle wrapper. From a terminal at the repository root, the release build is:

```text
# macOS/Linux
./gradlew assembleRelease

# Windows PowerShell
.\gradlew.bat assembleRelease
```

The generated APK is:

```text
app/build/outputs/apk/release/app-release.apk
```

Release signing requires a local keystore and keystore.properties. Independent signed releases are planned; debug builds are currently available through CI. Keep signing credentials private and backed up.

Useful verification commands are:

```text
# macOS/Linux
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest

# Windows PowerShell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

Debug APKs are built for 64-bit ARM devices only (`arm64-v8a`); use the timestamped debug APK produced by `assembleDebug` for device handoff testing.

For machine setup details and the manual test matrix, see [`docs/setup.md`](docs/setup.md) and [`docs/testing.md`](docs/testing.md).

## Design inspiration and attributions

Tomeward Mobile's interface and interaction ideas were informed by the clarity and workflows of [Plex](https://www.plex.tv/), [Komga](https://komga.org/), [Audiobookshelf](https://www.audiobookshelf.org/), and [Suwayomi](https://suwayomi.org/). These projects are inspirations only; Tomeward Mobile is an independent fork and is not affiliated with, endorsed by, or sponsored by them.

## License and acknowledgements

Tomeward Mobile is licensed under the [GNU General Public License, version 3](LICENSE). 

Third-party libraries and embedded assets remain under their respective licenses. See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for the dependency and attribution inventory. See [`docs/privacy.md`](docs/privacy.md) for the app's local-data and network behavior.

Thank you to the BookOrbit maintainers and contributors for the server and library experience that inspired this app, to the Readium Foundation and open-source library authors whose work makes the reader possible, and to everyone who tests Tomeward Mobile and reports issues.
