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

## Automatic public character contributions

While the app is active, it checks for updated caption patterns about once a minute. The app matches captions on the device for incoming character cards posted by bots in public groups and original posts in public channels. A card needs a name and at least one of anime, character ID or rarity. This feature works automatically, independently of Search Nebula and the optional Cheatbot lookup. **Nebulagram Settings → Chat** explains what it shares.

A match sends the extracted character fields, pattern ID and version, source type, unique media ID, media type, size, dimensions, MIME type, duration and available local fingerprints to api.aoinetwork.in. The service sees the connecting IP and can recognize repeated media. A random event ID identifies each contribution for retries. Up to 512 pending entries per account are kept locally. Logout clears that account’s queue. Upgrading from 7431 clears all pending contributions from the earlier policy before any upload.

The contributor skips personal conversations (including direct bot chats), private groups and channels, user posts in groups, forwards, protected, ephemeral, paid, secret and hidden media. It starts no media downloads. It sends no media files, full captions, chat IDs, message IDs, account IDs, file references or access hashes.

## Privacy

Only a manual search can upload an image. The app prefers the Telegram photo size selected by the bot’s default rules if available locally, falling back to the displayed photo. It re-encodes the pixels as JPEG at up to 1280 px on the long side. The JPEG goes to `https://api.aoinetwork.in/api/v1/identify`. Send only images you have permission to share with this service. It can receive your network address and the image pixels. Its retention practices depend on the service operator. This JPEG request omits captions, Telegram IDs, file names and original metadata. Scrolling never triggers model inference.

In bot chats and public or private groups, **Search Nebula** also appears on regular photos with saving or forwarding restricted. When the photo or chat has this restriction, tap **Send** to confirm each new upload. Only confirm if you have permission to share the photo. Telegram’s restrictions still apply to the original message and media. Secret chats, disappearing media, paid media, unrevealed spoilers, and protected photos in broadcast channels and personal chats with other people are excluded.

Successful manual results, including “No match found”, are cached locally per account and Telegram photo ID until logout or app data removal. Reading or copying an existing result uses the local cache. A separately uploaded copy with a new Telegram photo ID may need a new search.

## Save a file from a group or channel

Download the attachment in the chat first. Long-press it and choose **Save to gallery** for a photo or video, or **Save to downloads** for a PDF or other document. For photos and videos you can also use the viewer’s **⋮** menu. If only part of a video has streamed, finish downloading a quality before saving it.

For protected content, confirm only if you have permission to save a copy. The action copies one selected attachment, even in an album. Photos and videos appear in the gallery. Documents, music files and GIFs saved through this confirmation go to **Downloads → Nebulagram**. Apps with access to these locations may see the copy. Saving sends nothing to Nebula.

This action works independently of the Nebula search setting. It excludes personal conversations, secret chats, disappearing and view-once media, hidden spoilers, paid media, voice and video notes, and live photos. Forwarding and sharing controls stay unchanged.

## Build and contribute

See [the signing and GitHub Actions guide](BUILDING.md) and [the change list](CHANGES.md). Build artifacts are available under **Actions → Build** in the repository you push to. The project uses the existing Nekogram workflows and pinned submodules.

## Credits and licensing

Based on [Nekogram](https://github.com/Nekogram/Nekogram/tree/059479b0b19ef918c000246a928ffd04ee9a2188) 13.4.6 and [Telegram for Android](https://github.com/DrKLO/Telegram). Credit goes to their developers, designers, translators and contributors. Upstream links in Settings identify the original projects. This fork has no official affiliation with Telegram or Nekogram.

The original [GNU GPL version 2 license](LICENSE), copyright notices and third-party terms remain in effect. When distributing modified binaries, provide the corresponding source, build instructions and required notices under the applicable licenses. Keep personal signing keys private.

[Telegram API](https://core.telegram.org/api) · [MTProto](https://core.telegram.org/mtproto) · [Nekogram website](https://nekogram.app) · [Upstream translations](https://neko.crowdin.com/nekogram)
