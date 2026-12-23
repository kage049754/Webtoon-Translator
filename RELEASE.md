# IRISORA Android release procedure

## Release signing status

The optimized `phone` APK is a CI debug-signed ARM64 testing build. It is not the production release artifact. The `release` build type now accepts a stable signing key through environment variables and refuses direct release packaging unless the signing preflight succeeds.

The signed-release workflow produces a verified ARM64 APK artifact only when all four signing secrets are configured. When none are present, the preflight reports that no release APK was built and skips the signing job. A partially configured set fails the workflow rather than producing an unsigned artifact.

## Create and protect the signing key

Create a dedicated upload/release keystore on a trusted machine:

```sh
keytool -genkeypair -v \
  -keystore irisora-release.jks \
  -alias irisora \
  -keyalg RSA -keysize 2048 \
  -validity 10000
```

Keep at least two secure offline backups of the keystore and its passwords. Losing or replacing the key prevents signed updates from upgrading installations signed with the original key. Never commit the keystore, its Base64 representation, passwords, or private-key material to Git.

Convert the keystore to a single-line Base64 value:

- Linux: `base64 -w0 irisora-release.jks`
- macOS: `base64 -i irisora-release.jks | tr -d '\n'`
- PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("irisora-release.jks"))`

In GitHub, open **Settings → Secrets and variables → Actions** and add these repository secrets:

| Secret | Value |
|---|---|
| `IRISORA_RELEASE_KEYSTORE_BASE64` | Single-line Base64 keystore contents |
| `IRISORA_RELEASE_STORE_PASSWORD` | Keystore password |
| `IRISORA_RELEASE_KEY_ALIAS` | `irisora` (or the alias chosen above) |
| `IRISORA_RELEASE_KEY_PASSWORD` | Private-key password |

The workflow never prints secret values. It creates the temporary keystore under the hosted runner's temporary directory, uses it for signing, and deletes that file before the job ends. The hosted runner is also discarded after the job.

## Build a release APK

1. Update `versionCode` and `versionName` in `app/build.gradle.kts` before each release. `versionCode` must increase for every update intended to install over an earlier release.
2. Merge the reviewed release commit into the selected release branch.
3. Create and push a version tag such as `v1.0.1` from that exact commit, or run **Build signed IRISORA release APK** using **Actions → Run workflow**. The manual option appears only after `.github/workflows/release.yml` is present on the repository's default branch. Until then, use the version-tag trigger from a commit that contains the workflow file.
4. Open the workflow run. A signed build is available as artifact `irisora-release-arm64-apk` only when signing preflight and signature/ABI checks pass.
5. Record the APK SHA-256 and signing certificate digest from the workflow log with the release notes.

The workflow does not publish a GitHub Release automatically. Its verified APK artifact is retained for 90 days.

## Install and upgrade behavior

- The release APK contains ARM64 native libraries only. Use it only on an ARM64 Android phone.
- A release-signed APK will not upgrade an installation signed with a different debug key. Before the first production install, uninstall a CI debug-signed test build if Android reports a signature mismatch. Uninstalling can reset locally stored app settings.
- For future updates, reuse the exact same keystore and alias. Increment `versionCode` and verify the update path from the preceding release.
- The test APK's successful emulator checks are not a substitute for physical-device installation, overlay, OCR, offline/online translation, Studio, rotation, low-memory, and zero-retention smoke tests.

## Release gate

Do not announce a production release until all of the following have evidence:

- A signed ARM64 APK is produced by the secret-backed workflow and independently verifies with `apksigner`.
- The SHA-256 and signing-certificate digest are recorded.
- The APK installs and updates on a supported physical ARM64 phone.
- Overlay start/stop, screen capture, OCR, offline translation, explicitly consented online translation, image studio, and cancellation are exercised on-device.
- Session images, OCR text, translations, and temporary artifacts are absent after success, cancellation, failure, app exit, and process restart.
- Accessibility, permissions, privacy disclosures, and supported-device limitations are reviewed.

Passing CI or producing an installable APK alone does not satisfy this release gate.
