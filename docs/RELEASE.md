# Android Release Operations

## One-time signing-key setup

Create the release keystore on a device you control. Keep at least two secure offline backups. Do not put the keystore, passwords, alias credentials, or their Base64 output in Git, an issue, a chat, or an APK.

Example on Termux/Linux (requires a Java JDK with `keytool`):

```sh
keytool -genkeypair -v \
  -keystore ff-monitor-release.jks \
  -alias ff-monitor-release \
  -keyalg RSA -keysize 3072 -validity 10000
```

Use a strong unique keystore password and key password. Record the alias and passwords in a password manager. Do not share them.

Create the Base64 value locally:

- Termux/Linux: `base64 -w 0 ff-monitor-release.jks`
- Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("ff-monitor-release.jks"))`

Copy the Base64 output directly into the GitHub repository Actions secret named `RELEASE_KEYSTORE_BASE64`. Do not paste it into a chat or commit it.

## Configure GitHub Actions secrets

In the repository, open Settings → Secrets and variables → Actions → New repository secret. Add:

| Secret | Value |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Base64 keystore content |
| `RELEASE_KEYSTORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Alias used when generating the key |
| `RELEASE_KEY_PASSWORD` | Key password |

The workflow intentionally stops if any secret is missing. Secrets are only exposed to the release job and are not printed by the workflow.

## Publish a release

Do not publish a production release until the release checklist below is complete. Once approved, create and push a new semantic version tag:

```sh
git tag v0.1.0
git push origin v0.1.0
```

The Android Release workflow runs tests, builds the signed APK, generates `SHA256SUMS.txt`, and publishes both files in GitHub Releases. Each future release must use a new, higher version tag (for example `v0.2.0`). Never replace an already distributed version with a different APK under the same version.

The workflow derives Android `versionName` from the tag and computes a monotonically increasing `versionCode` from major/minor/patch. Keep version components within the workflow's supported range.

## Upgrade compatibility

For a direct APK update, keep the application ID unchanged and sign every update with the same signing key. Increase `versionCode) for every published APK. Preserve user data through tested SQLite migrations. Debug builds use the separate `.debug` application ID and cannot update the release installation.

If the signing key is lost, future APKs signed with a replacement key generally cannot update existing direct-download installations. Back up the original keystore and credentials securely.

## Pre-release checklist

- [ ] Latest PR head has successful CI tests and debug build.
- [ ] Physical-device install, capture consent, stop notification, rotation and cleanup tests pass.
- [ ] Android version/OEM compatibility checks pass for the declared support matrix.
- [ ] Database migration and old-to-new APK upgrade tests pass.
- [ ] Manifest permissions and privacy behavior are audited.
- [ ] Release keystore backup is verified; no signing material is in Git.
- [ ] Signed APK signature and SHA-256 checksum are verified.
- [ ] Release notes describe actual changes and known limitations.

## Update delivery status

GitHub Releases provides manual APK download. An in-app update checker and installer handoff are not implemented yet. Android requires user approval for installing updates from outside an app store.
