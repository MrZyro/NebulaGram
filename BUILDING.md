# Build Nebulagram on GitHub

The existing **Build** workflow creates two signed APKs on pushes, one for ARM64 phones and one universal APK. Set up the seven required repository secrets before pushing. Never send a signing key, token or password in a chat or commit one to the repository.

## 1. Prepare the repository

Create an empty GitHub repository named `Nebulagram` under your account. Keep push access limited to trusted maintainers. Branch builds have access to signing credentials. For a GitHub fork, enable workflows in the **Actions** tab. Allow the actions used by the two workflows under **Settings → Actions → General**.

Use the supplied repository directly, or clone the full Git bundle. The bundle includes the Git history and all 28 pinned submodule references. Cloning the bundle creates a local `origin`, so rename it before adding your GitHub URL.

```sh
git clone Nebulagram.bundle Nebulagram
cd Nebulagram
git remote rename origin local-bundle
git remote add origin https://github.com/YOUR_USERNAME/Nebulagram.git
```

If you have the push-ready working directory, skip the clone and rename lines. It already has an `upstream` remote. If you downloaded the source ZIP, follow `ZIP-SETUP.md` in the extracted folder. Keep the submodule references intact. GitHub downloads the dependencies recursively.

## 2. Register your Telegram client

Sign in to [my.telegram.org](https://my.telegram.org), open **API development tools**, and create or select your Android application. Use **Nebulagram** for its name. Record `api_id` and `api_hash`. Register your own application and review the [Telegram API terms](https://core.telegram.org/api/terms). These client values are compiled into the APK. A GitHub secret protects their handling in the repository and CI, but cannot conceal them from someone inspecting the APK.

## 3. Create the signing key

Use a JDK with `keytool`. Work in a private directory outside the repository. If you already have a release keystore, keep its existing alias and passwords.

```sh
keytool -genkeypair -v -keystore nebulagram.jks -storetype JKS -alias nebulagram -keyalg RSA -keysize 4096 -validity 10000
keytool -list -v -keystore nebulagram.jks -alias nebulagram
```

Follow the interactive prompts. If you press Enter to reuse the store password for the key, set both password secrets to the same value. Save the certificate SHA-1 and SHA-256 fingerprints for Firebase. Back up the JKS and credentials securely. Android requires the same signing identity for future direct APK updates.

## 4. Configure Firebase

1. Create a project in [Firebase Console](https://console.firebase.google.com/).
2. Register Android app `in.aoinetwork.nebulagram`. Add the signing certificate fingerprints.
3. Register `in.aoinetwork.nebulagram.beta` in the same project for debug builds. Add the fingerprints of its signing key if different.
4. Configure Firebase Cloud Messaging and download a fresh **google-services.json**. Verify that `client[].client_info.android_client_info.package_name` includes the release ID. Include the beta client for debug builds. A service-account private key is the wrong file.
5. Keep this file outside the repository. CI decodes it into `TMessagesProj_App/google-services.json`. Compiling Firebase support alone does not guarantee Telegram push delivery for an independently registered client.

## 5. Encode files and add secrets

Use standard Base64, one line per file, with no prefix, wrapping, added quotes or spaces. Copy the encoded contents into the corresponding secret. In a private terminal on Linux or macOS run each command separately.

```sh
base64 < nebulagram.jks | tr -d '\r\n'
base64 < google-services.json | tr -d '\r\n'
```

In Windows PowerShell run each line separately and paste from the clipboard before running the next.

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\nebulagram.jks).Path)) | Set-Clipboard
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\google-services.json).Path)) | Set-Clipboard
```

Open **Settings → Secrets and variables → Actions → Secrets → New repository secret**. Add these entries exactly, one at a time. Plain-text values need no quotes or extra line breaks.

| Required name | Value |
|---|---|
| `KEYSTORE_JKS` | Single-line Base64 of the binary JKS |
| `KEYSTORE_PASSWORD` | Plain-text store password |
| `KEY_ALIAS` | Plain-text alias such as `nebulagram` |
| `KEY_PASSWORD` | Plain-text private-key password |
| `API_ID` | Positive decimal Telegram API ID |
| `API_HASH` | 32 hexadecimal characters from Telegram |
| `GOOGLE_SERVICES_JSON` | Single-line Base64 of the Firebase Android JSON file |

### Optional integrations

Leave unused secrets unset. **Nebula needs no API key.** Gradle generates `BuildConfig` from local properties. `Extra.java` reads those fields automatically.

| Optional name | Value and effect |
|---|---|
| `MAPS_API_KEY` | Plain-text Google Maps SDK for Android key. Restrict it to the package and signing SHA-1. Google map tiles require this key. |
| `HELPER_BOT_ID` | Decimal bot user ID without an `L` suffix. Supply with the username. |
| `HELPER_BOT_USERNAME` | Username without `@`. Use only a bot you control and trust that implements Nekogram's inline update, config and cloud storage protocols. Creating a blank bot alone will not enable them. Without a helper, manual update checks open the Releases page. |
| `SENTRY_DSN` | Plain-text HTTPS DSN from your Sentry project for runtime crash reporting. |
| `SENTRY_PROPERTIES` | Single-line Base64 of the Sentry CLI properties file for symbol and source uploads. Providing it enables uploads to your Sentry account. |
| `RELEASE_BOT_TOKEN` | Plain-text BotFather token for the optional Telegram release announcement. |
| `RELEASE_CHANNEL_ID` | Signed decimal channel ID, typically beginning with `-100`. Give the release bot permission to post there. Supply both release secrets to enable posting. |

For Sentry uploads, create `sentry.properties` outside the repository. Replace the example values with your project slugs and an upload token authorized for that project. Encode the entire file as above.

```properties
defaults.url=https://sentry.io/
defaults.org=your-organization
defaults.project=your-android-project
auth.token=your-upload-token
```

## 6. Push and download the APK

```sh
git push -u origin main
```

1. Open **Actions → Build** and select the push. The workflow uses Ubuntu 24.04, Temurin 25, SDK and build tools 37 (plus 36 for Media3), NDK 27.3.13750724 and CMake 3.22.1. Native compilation is resource-intensive, particularly on a cold runner.
2. Wait for **build** and **startup** to pass. The latter tests both signed packages on Android 15, including switching from Universal to ARM64.
3. Download **one** artifact. Choose **Nebulagram-…-ARM64-extract** for an arm64-v8a phone or **Nebulagram-…-Universal-extract** if unsure. In the phone’s Files app, extract the ZIP to internal storage and open the APK inside. Keep the old app installed to update it in place. If extraction fails, download the archive again. The run summary gives the exact size and SHA-256 of the extracted APK. GitHub Releases still offer standalone APKs.
4. The build runs on every branch push. Version tags matching `v*` use **Release**, which calls **Build** and publishes a GitHub release. Only push those tags when you intend to publish. Telegram posting requires both optional release secrets. Regular pushes upload Actions artifacts only. The app's download link points to your repository's Releases page on CI builds.

The universal APK contains arm64-v8a, armeabi-v7a, x86 and x86_64 libraries. The first build compiles all four. Later builds reuse the compiled release libraries when the native source tree (including submodule pins), Gradle build inputs for JNI, release package and signing certificate match. Check **Restore matching release libraries** in the build log. To force a fresh native build, delete the matching `native-release-` cache under **Actions → Caches** before rerunning.

## Troubleshooting and local builds

- A missing-secret failure names the absent entries. If Firebase reports no matching client, download a fresh JSON from the right project. For signing failures, check the alias and passwords with `keytool -list` and re-encode the original binary.
- If submodule paths are missing, verify `git ls-files --stage` shows 28 entries with mode `160000`. Use the bundle or restore the ZIP's references before pushing.
- If a hosted runner runs out of disk, memory or time during the native build, use a larger Linux runner in the existing workflow. Monitor the failed step's log. No runner subscription is required by default.
- For local builds, install the toolchain above, set `ANDROID_HOME`, run `git submodule update --init --recursive --depth 1` and put Firebase JSON in `TMessagesProj_App`. Set `storeFile` to the absolute JKS path and supply `storePassword`, `keyAlias`, `keyPassword`, `apiId` and `apiHash` in untracked `local.properties` using Java properties escaping. Use `sourceUrl=https://github.com/YOUR_USERNAME/Nebulagram` for local source and download links. Optional properties are `helperBotId`, `helperBotUsername`, `mapsApiKey` and `sentryDsn`. Run `./gradlew assembleRelease`. Local builds without a release key inherit the upstream debug signing fallback. Never distribute such an APK as your signed release.

## Verification on Android

Install alongside Telegram and Nekogram. Confirm the launcher label, independent login, notifications, contact sync, version credits and media folders. Open a conversation with photos and verify that scrolling only sends IDs and optional cached-media fingerprints while auto lookup is enabled. Deploy the updated lookup server before installing build 7428. Verify that cached videos and GIFs can show names while playback still works. A known photo shows a copyable name and “from Cheatbot”. Unknown photos stay silent. Confirm Search Nebula replaces the automatic result, including when the lookup is still pending. Disable auto lookup and verify that scrolling sends no requests to the service. Test a normal image tap, a button tap, fast repeated taps, scrolling a pending result off screen, and reopening after restart. Check that results stay with the correct image and account. Turn the button off and back on. Include albums, portrait and landscape images, captions above and below, reactions, timestamps, bot keyboards, dark mode, RTL text, TalkBack, hidden spoilers and protected chats. Use your own test images when verifying real uploads.

Run the mocked protocol tests with `./gradlew :TMessagesProj:testDebugUnitTest --tests 'tw.nekomimi.nekogram.nebula.*'`. They do not contact the live API.
