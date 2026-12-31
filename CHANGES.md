# Nebulagram changes

Modified on 2026-12-30 from [Nekogram 13.4.6](https://github.com/Nekogram/Nekogram/commit/059479b0b19ef918c000246a928ffd04ee9a2188). The upstream license, Git submodule pins and internal Java package names remain intact. The tables cover every changed file. Related translations and variant resources are grouped.

## Build 7433

- `TMessagesProj_App/src/main/AndroidManifest.xml` requests internal installation to match the native startup check. `TMessagesProj_App/build.gradle` packages native libraries for direct loading without installer extraction.
- `.github/workflows/build.yml` checks archive integrity and native alignment, reports APK sizes and checksums and tests both signed variants on Android 15. Each Actions ZIP contains a single APK. `.github/workflows/release.yml` extracts the same APKs for release publishing.
- `BUILDING.md` describes mobile installation. `gradle.properties` increments the version for in-place updates.

## Build 7432

- `NebulaGallery.java` routes downloaded videos to the gallery and documents to Downloads. It checks file size, looks for a completed alternate video quality and verifies the selected attachment again after confirmation.
- `ChatActivity.java`, `PhotoViewer.java` and `strings_nebula.xml` provide the menu options, permission reminders and save feedback for single attachments.
- `MediaController.java` passes the sanitized download name to Android’s MediaStore. `NebulaGalleryTest.java` covers destinations, names, partial files, exclusions and selection changes.
- `README.md` explains the steps and `gradle.properties` sets the new build number.
- `LaunchActivity.java`, `MainTabsActivity.java` and `NekoChatSettingsActivity.java` replace the contribution prompt and toggles with a permanent explanation in Chat settings. The optional community invitation is independent.
- `Contributions.java`, `PublicCharacterCards.java` and `PublicCharacterCardsTest.java` restrict automatic submissions to public character posts and discard the previous queue on upgrade.

## Build 7431

- Replaced the default launcher, notification, introduction, Android 12 splash and store artwork with the NebulaGram orbit mark. The Aoi community invitation can be skipped. Both links remain in Settings.

- Added an initial disclosure, contribution setting and separate personal-chat opt-in. Matching runs on loaded, new and edited captions with RE2/J.
- Added pattern version checks, a per-account offline queue, late local fingerprints, logout cleanup and lookup miss invalidation.
- Run CaptionRulesTest with the other Nebula unit tests. Check opt-out before and after restart and verify only character fields and media metadata reach the API.

## Build 7430

- `NebulaGallery.java`, `ChatActivity.java` and `PhotoViewer.java` add a confirmation for saving a single protected group or channel photo from the chat menu or viewer. The existing gallery writer handles the local file.
- `strings_nebula.xml` provides the confirmation text. `NebulaGalleryTest.java` checks media eligibility and photo identity.
- `README.md` documents the action and `gradle.properties` increments the build number. `.github/workflows/build.yml` starts the exported activity directly in the Android 15 startup test.

## Build 7429

- `TMessagesProj_App/build.gradle` limits release APKs to arm64-v8a and universal. The universal APK keeps support for all four CPU architectures.
- `.github/workflows/build.yml` and `TMessagesProj/build.gradle` reuse matching compiled release libraries. The workflow checks both APKs, uploads them directly and uses the universal APK for the emulator test.
- `.github/workflows/release.yml` publishes the same two APKs. `BUILDING.md` documents the downloads and cache. `gradle.properties` increments the build number.

## Build 7428

- `CheatbotHash.java`, `CheatbotMedia.java` and `CheatbotHashTest.java` compute and test local file SHA-256, photo pHash and video or GIF frame fingerprints. The limits are 10 MiB for photos, 32 MiB for video files, 8 megapixels for decoded frames and 5 minutes for video frame extraction. Unsupported files still use the ID lookup.
- `CheatbotClient.java` and `CheatbotLookup.java` bind optional fingerprints to each ID in the batch and handle late downloads, disabled lookup and logout.
- `NebulaCache.java`, `NebulaController.java`, `NebulaOverlay.java`, `NebulaResultLayout.java` and `ChatMessageCell.java` add video and GIF labels without starting a model search or changing playback controls.
- `strings_nebula.xml` explains the data sent. `gradle.properties` increments the build number. `README.md`, `BUILDING.md` and this change list document deployment, privacy and verification.

## Build 7427

- `CheatbotClient.java` and `CheatbotClientTest.java` encode and verify Kurigram file unique IDs and the ID-only batch API.
- `CheatbotLookup.java`, `NebulaController.java` and `NebulaOverlay.java` schedule visible photos, cache results and discard stale responses after manual search, logout or opt-out.
- `NebulaClient.java` shares its API origin. `NebulaResultLayout.java` adds the copyable source line.
- `NekoConfig.java`, `settings/NekoChatSettingsActivity.java` and `strings_nebula.xml` add the automatic lookup setting and describe the data sent.
- `gradle.properties` increments the app build. `README.md`, `BUILDING.md` and this file document the feature and its checks.

## Nebula

The new Java classes live in `TMessagesProj/src/main/java/tw/nekomimi/nekogram/nebula/`.

| File | Reason |
|---|---|
| `NebulaClient.java` | Send one JPEG per search with bounded timeout, busy retry and readiness check. |
| `NebulaResult.java` | Validate JSON, order faces, cap alternatives and keep HTML out of results. |
| `NebulaImageHelper.java` | Downscale and re-encode image pixels on a worker. |
| `NebulaCache.java` | Keep compact per-photo results in memory and private preferences. |
| `NebulaController.java` | Check privacy, deduplicate uploads, update visible cells and expire notices. |
| `NebulaPhotoAccess.java` | Apply the same search and upload confirmation rules to both chat and message restrictions. |
| `NebulaOverlay.java` | Draw and hit-test the rounded search button and assemble album results. |
| `NebulaResultLayout.java` | Measure and draw plain text in the chat bubble. |
| `TMessagesProj/src/test/java/tw/nekomimi/nekogram/nebula/NebulaClientTest.java` | Mock requests, statuses, malformed data and retries. |
| `TMessagesProj/src/test/java/tw/nekomimi/nekogram/nebula/NebulaPhotoAccessTest.java` | Check restricted bot chats, groups, supergroups, broadcast channels and personal chats. |

## Android integration

Java paths below start at `TMessagesProj/src/main/java/`. Prefix the Telegram rows with `org/telegram/` and the fork rows with `tw/nekomimi/nekogram/`.

| Telegram file | Reason |
|---|---|
| `ui/Cells/ChatMessageCell.java` | Bind the overlay to real media coordinates and reserve space without editing a message. |
| `ui/Cells/ChatMessageAccessibilityNodeProvider.java` | Announce the result and expose the search action to TalkBack. |
| `ui/ChatActivity.java` | Allow the feature in eligible chat views only. |
| `messenger/UserConfig.java` | Clear recognition data on logout. |
| `messenger/LocaleController.java` | Keep the packaged app name across language changes. |
| `messenger/AndroidUtilities.java`, `messenger/ImageLoader.java`, `messenger/MediaController.java` | Rename visible media folders. |
| `messenger/ContactsController.java`, `ui/LaunchActivity.java` | Use the installed package for accounts and contact links, and update invite links. |
| `messenger/BuildVars.java` | Point shared downloads at the fork's releases. |
| `ui/Cells/SessionCell.java`, `ui/SessionBottomSheet.java`, `ui/SessionsActivity.java` | Show the new local session name while recognizing original Nekogram sessions. |

| Fork file | Reason |
|---|---|
| `NekoConfig.java`, `settings/NekoChatSettingsActivity.java` | Persist the default-on toggle and describe the upload in Chat settings. |
| `settings/NekoSettingsActivity.java` | Show fork source, license and upstream project credits. |
| `Extra.java`, `helpers/remote/BaseRemoteHelper.java`, `helpers/CloudStorageHelper.java` | Disable unconfigured helper bots and finish callbacks without hanging. |
| `helpers/AnalyticsHelper.java` | Skip Sentry setup when no DSN is supplied. |

## Android resources

Paths start at `TMessagesProj/src/`.

| File or group | Reason |
|---|---|
| `main/AndroidManifest.xml` | Scope contact intent filters to the application ID. |
| `main/res/xml/` and `debug/res/xml/`, each containing `auth.xml`, `auth_menu.xml`, `contacts.xml` and `sync_contacts.xml` | Keep the authenticator, account settings target, contact MIME types and sync adapter separate in both variants. |
| `main/res/values/ids.xml` | Reserve the accessibility action ID. |
| `main/res/values/strings_nebula.xml` | Add Nebula controls, messages and credits. |
| `main/res/values/strings.xml` | Change app labels and remove a stray backslash rejected by the Android resource compiler. |
| `main/res/values/strings_neko.xml` | Rebrand app, settings and version strings. Preserve original project links and credit. |

Localized files use `main/res/values-<qualifier>/`. Each qualifier below identifies one changed file.

- `strings.xml` — Change the Android application labels. Qualifiers include `ar`, `de`, `es`, `it`, `ko`, `nl`, `pt-rBR`, `ru`, `uk`.
- `strings_neko.xml` — Update app and settings names in bundled translations. Qualifiers include `ar`, `az`, `b+zh+Dg`, `be`, `bn`, `ca`, `cs`, `da`, `de`, `el`, `eo`, `es`, `fa`, `fi`, `fr`, `he`, `hi`, `hu`, `id`, `it`, `ja`, `kk`, `ko`, `ky`, `lv`, `nl`, `no`, `pl`, `pt-rBR`, `pt`, `ro`, `ru`, `si`, `sr`, `sv`, `th`, `tr`, `uk`, `uz`, `vi`, `zh-rCN`, `zh-rTW`.

## Build and documentation

| File | Reason |
|---|---|
| `gradle.properties`, `settings.gradle` | Change the application ID and project name. |
| `build-logic/convention/src/main/kotlin/org/telegram/plugin/TelegramBuildAppPlugin.kt` | Rename APK artifacts while retaining ABI suffixes. |
| `TMessagesProj/build.gradle` | Generate shared credential fields, a source URL and safe defaults for optional services. |
| `TMessagesProj_App/build.gradle` | Make Sentry uploads and Maps credentials optional. |
| `.github/workflows/build.yml` | Build pushes on hosted Ubuntu, validate secrets and verify signed APKs. |
| `.github/workflows/release.yml` | Grant checkout read access and gate Telegram publishing on its credentials. |
| `.gitignore` | Exclude common private signing files. |
| `README.md`, `BUILDING.md`, `CHANGES.md` | Document usage, privacy, credits, keys, build steps, tests and changes. |
