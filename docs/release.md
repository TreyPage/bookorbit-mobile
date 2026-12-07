# TomeWard Mobile release process

The installed application ID is `com.treypage.tomeward`. Keep it and the release signing certificate unchanged; the inherited Kotlin namespace is intentionally retained for compatibility. Increment versionCode for each distributed build and use a matching stable versionName and v-prefixed Git tag.

Merge reviewed PRs only after CI passes. Publish a release only when the planned milestone is ready. From GitHub, create a release with the tag `vX.Y.Z` pointing at the validated commit, or use the Android Release workflow's manual dispatch with an existing tag. The workflow validates the tag, runs tests, builds signed APKs, verifies the pinned signing certificate, and creates or updates release assets. Do not publish intermediate changes as separate releases.

The four assets retain the stable filename convention `Tomeward-Mobile-X.Y.Z.apk`, `-arm.apk`, `-x86.apk`, and `-x86_64.apk`. The universal filename is the in-app updater contract; do not rename it for branding. Keep signing secrets in GitHub Actions. Never commit signing keys or passwords.

Test installation over the previous signed version, preservation of downloads and settings, reading/listening, requests and tools on a real device before marking a milestone complete. Original upstream history and license notices remain intact.
