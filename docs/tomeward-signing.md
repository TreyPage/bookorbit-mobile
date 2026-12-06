# Tomeward production signing

Do not publish a release until the debug CI run for the intended commit is green and device smoke tests pass. No signing credentials belong in Git.

## Generate a permanent key locally

From a private directory outside the repository, with JDK 17 available:

```powershell
keytool -genkeypair -v -keystore tomeward-release.jks -alias tomeward -keyalg RSA -keysize 4096 -validity 10000
keytool -exportcert -keystore tomeward-release.jks -alias tomeward -file tomeward-release.der
Get-FileHash .\tomeward-release.der -Algorithm SHA256
```

Back up the keystore and password securely. The SHA256 hash of the DER certificate is public. Replace the placeholder in `app/src/main/assets/release-signer-sha256.txt` with the 64 hexadecimal characters only and commit that fingerprint. Never commit the keystore, DER private key material or passwords. The DER certificate exported above contains only public certificate material.

Configure repository Actions secrets:
- RELEASE_KEYSTORE_BASE64: base64 of the JKS file
- RELEASE_STORE_PASSWORD: keystore password
- RELEASE_KEY_ALIAS: tomeward
- RELEASE_KEY_PASSWORD: key password

For the base64 secret, with authenticated GitHub CLI:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\tomeward-release.jks).Path)) | gh secret set RELEASE_KEYSTORE_BASE64 --repo TreyPage/tomeward-mobile
```

Set the password secrets securely via GitHub Settings > Secrets and variables > Actions. Do not share them in chat.

## Release

After CI and device tests, commit the public fingerprint and verify CI. Check that versionName and versionCode are correct, then tag the tested main commit:

```powershell
git tag v1.0.0
git push origin v1.0.0
```

The tag workflow tests, builds and verifies signed APKs before publication. Debug application ID is distinct; debug data is not automatically migrated into the production installation. Keep the key for all subsequent releases. Increment versionCode and versionName for each release and create matching release notes before tagging.

## Smoke tests

- Fresh install on the Samsung tablet; connect to server and verify library.
- Open ebook, listen to audiobook, confirm progress sync and offline playback.
- Open More > Manage server; confirm management login, navigation, request/maintenance pages, close, and return to native reading. Verify separate native and web accounts do not overwrite each other.
- Verify unsupported WebView and TLS errors fail closed.
- Signed upgrade from a prior production build must preserve data (once a prior build exists).

Shared login and native handoff are future implementation work. Do not claim those capabilities for this build.
