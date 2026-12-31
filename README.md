# Nebulagram

Nebulagram is an unofficial Telegram client based on [Nekogram](https://github.com/Nekogram/Nekogram) for Android. The release application ID is `in.aoinetwork.nebulagram`. The debug build adds `.beta`. You can install Nebulagram alongside Telegram and Nekogram. Each installation has its own login and app data.

## Search a photo

Tap **Search Nebula** in the upper-left corner of a photo. Nebula identifies characters and shows the result below the image, inside your local chat bubble. Tap a result row to copy that character’s name to the Android clipboard. For multiple faces or suggestions, tap the row you want. In albums, each photo has its own button. Results identify the photo by number. Telegram captions, message contents and bot buttons stay unchanged.

The button defaults to on. Switch it off in **Settings → Nebulagram Settings → Chat → Nebula button** to hide the feature. The default launcher, startup and introduction screens use the NebulaGram orbit mark.

## Automatic name lookup

**Settings → Nebulagram Settings → Chat → Cheatbot auto lookup** is on by default. It works while the Nebula button is enabled. Turning only auto lookup off keeps manual search available.

For eligible photos, videos and GIFs visible in a chat, the app sends batches of up to 12 Telegram file unique IDs to `https://api.aoinetwork.in/api/v1/cheatbot/lookup`. This includes eligible bot and group media with forwarding restrictions. The service sees your network address and can recognize repeated IDs or fingerprints. The app sends no media bytes, Telegram file reference, access hash, sendable file ID, caption, chat, message or account ID during automatic lookup.

If Telegram already has a complete local copy, the app can include its SHA-256 and a perceptual hash of photo pixels, or up to three frame hashes for video and GIF. The app samples the quarter, middle and three-quarter points. It never downloads extra media for this lookup. The worker can also derive a stable identifier from older bot file IDs stored in MongoDB. An exact identifier takes priority over a fingerprint. Hash matches are best effort and may change with image quality, edits or frame timing.

A hit shows **Name · from Cheatbot**. Tap the line to copy the name. Misses and service failures stay silent. On photos, Search Nebula replaces this line and takes priority over any late database response. Videos and GIFs keep their normal playback controls. Auto results are held in memory for up to an hour, with misses cached for five minutes. Turning the feature off clears them.

## Aoi community

Open [Aoi Network](https://t.me/aoinetwork) for updates or [Aoi Dev Chat](https://t.me/aoidevchat) for discussion. The optional invitation appears once after login. Both links are always available in Nebulagram Settings. Joining and leaving are handled by Telegram.

## Contribute characters

Build 7431 adds **Settings → Nebulagram Settings → Chat → Contribute characters**. The first-run notice offers Keep on (default) and Turn off. Nothing is contributed until you respond. Personal conversations require a separate opt-in for each account. Only share information you have permission to share. Disabling contributions clears saved outboxes and the personal-chat permission. Previously submitted records stay on the server. Automatic name lookup and manual search are independent settings.

While active, the app checks for new caption patterns at api.aoinetwork.in every minute. For incoming, loaded and edited bot, group and channel photo/video/GIF messages, it checks captions on the device. A match contributes the extracted name, available anime, rarity, character ID, price and rarity color, pattern ID and version, source type, media type, unique ID, dimensions, size, MIME type, duration and cached-file fingerprints. A random event ID deduplicates retries. Up to 512 pending items per account are saved locally. Server operators can see the connecting IP and patterns can recognize repeated media. Other users can look up names immediately.

Contributions exclude protected, ephemeral, paid, secret and hidden media. No original media, full caption, chat, message or account identifier, file reference or access hash is included. No media download is started. The queue retries temporary failures. Logout clears the account’s queue.

## Privacy

Only a manual search can upload an image. The app prefers the Telegram photo size selected by the bot’s default rules if available locally, falling back to the displayed photo. It re-encodes the pixels as JPEG at up to 1280 px on the long side. The JPEG goes to `https://api.aoinetwork.in/api/v1/identify`. Send only images you have permission to share with this service. It can receive your network address and the image pixels. Its retention practices depend on the service operator. This JPEG request omits captions, Telegram IDs, file names and original metadata. Scrolling never triggers model inference.

In bot chats and public or private groups, **Search Nebula** also appears on regular photos with saving or forwarding restricted. When the photo or chat has this restriction, tap **Send** to confirm each new upload. Only confirm if you have permission to share the photo. Telegram’s restrictions still apply to the original message and media. Secret chats, disappearing media, paid media, unrevealed spoilers, and protected photos in broadcast channels and personal chats with other people are excluded.

Successful manual results, including “No match found”, are cached locally per account and Telegram photo ID until logout or app data removal. Reading or copying an existing result uses the local cache. A separately uploaded copy with a new Telegram photo ID may need a new search.

## Save a group or channel photo

Download the photo in the chat, then long-press it or open it and tap **⋮ → Save to gallery**. For a protected photo, confirm only if you have permission to save it. Only the selected photo is copied, even in an album. Apps with access to your gallery may see it. Saving does not upload the photo to Nebula.

This extra action is independent of the Nebula search setting. It excludes private conversations, secret chats, disappearing and view-once photos, hidden spoilers, paid media, videos and live photos. The existing sharing and forwarding controls still apply.

## Build and contribute

See [the signing and GitHub Actions guide](BUILDING.md) and [the change list](CHANGES.md). Build artifacts are available under **Actions → Build** in the repository you push to. The project uses the existing Nekogram workflows and pinned submodules.

## Credits and licensing

Based on [Nekogram](https://github.com/Nekogram/Nekogram/tree/059479b0b19ef918c000246a928ffd04ee9a2188) 13.4.6 and [Telegram for Android](https://github.com/DrKLO/Telegram). Credit goes to their developers, designers, translators and contributors. Upstream links in Settings identify the original projects. This fork has no official affiliation with Telegram or Nekogram.

The original [GNU GPL version 2 license](LICENSE), copyright notices and third-party terms remain in effect. When distributing modified binaries, provide the corresponding source, build instructions and required notices under the applicable licenses. Keep personal signing keys private.

[Telegram API](https://core.telegram.org/api) · [MTProto](https://core.telegram.org/mtproto) · [Nekogram website](https://nekogram.app) · [Upstream translations](https://neko.crowdin.com/nekogram)
