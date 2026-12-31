# Nebulagram

Nebulagram is an unofficial Telegram client based on [Nekogram](https://github.com/Nekogram/Nekogram) for Android. The release application ID is `in.aoinetwork.nebulagram`. The debug build adds `.beta`. You can install Nebulagram alongside Telegram and Nekogram. Each installation has its own login and app data.

## Search a photo

Tap **Search Nebula** in the upper-left corner of a photo. Nebula identifies characters and shows the result below the image, inside your local chat bubble. Tap a result row to copy that character’s name to the Android clipboard. For multiple faces or suggestions, tap the row you want. In albums, each photo has its own button. Results identify the photo by number. Telegram captions, message contents and bot buttons stay unchanged.

The button defaults to on. Switch it off in **Settings → Nebulagram Settings → Chat → Nebula button** to hide the feature. The original launcher artwork is retained.

## Automatic name lookup

**Settings → Nebulagram Settings → Chat → Cheatbot auto lookup** is on by default. It works while the Nebula button is enabled. Turning only auto lookup off keeps manual search available.

For eligible photos visible in a chat, the app sends batches of up to 12 Telegram file unique IDs to `https://api.aoinetwork.in/api/v1/cheatbot/lookup`. This includes eligible bot and group photos with forwarding restrictions. The service sees your network address and can recognize repeated identifiers. This request contains no photo bytes, file reference, access hash, caption, chat, message or account ID. A file unique ID alone cannot download the photo.

A database hit shows **Name · from Cheatbot**. Tap the line to copy the name. An unknown ID or unavailable service leaves the bubble unchanged. A new upload of the same picture may have another ID. Search Nebula replaces this line and takes priority over any late database response. Auto results are held in memory for up to an hour, with misses cached for five minutes. Turning the feature off clears them.

## Privacy

Only a manual search can upload an image. The app prefers the Telegram photo size selected by the bot’s default rules if available locally, falling back to the displayed photo. It re-encodes the pixels as JPEG at up to 1280 px on the long side. The JPEG goes to `https://api.aoinetwork.in/api/v1/identify`. Send only images you have permission to share with this service. It can receive your network address and the image pixels. Its retention practices depend on the service operator. This JPEG request omits captions, Telegram IDs, file names and original metadata. Scrolling never triggers model inference.

In bot chats and public or private groups, **Search Nebula** also appears on regular photos with saving or forwarding restricted. When the photo or chat has this restriction, tap **Send** to confirm each new upload. Only confirm if you have permission to share the photo. Telegram’s restrictions still apply to the original message and media. Secret chats, disappearing media, paid media, unrevealed spoilers, and protected photos in broadcast channels and personal chats with other people are excluded.

Successful manual results, including “No match found”, are cached locally per account and Telegram photo ID until logout or app data removal. Reading or copying an existing result uses the local cache. A separately uploaded copy with a new Telegram photo ID may need a new search.

## Build and contribute

See [the signing and GitHub Actions guide](BUILDING.md) and [the change list](CHANGES.md). Build artifacts are available under **Actions → Build** in the repository you push to. The project uses the existing Nekogram workflows and pinned submodules.

## Credits and licensing

Based on [Nekogram](https://github.com/Nekogram/Nekogram/tree/059479b0b19ef918c000246a928ffd04ee9a2188) 13.4.6 and [Telegram for Android](https://github.com/DrKLO/Telegram). Credit goes to their developers, designers, translators and contributors. Upstream links in Settings identify the original projects. This fork has no official affiliation with Telegram or Nekogram.

The original [GNU GPL version 2 license](LICENSE), copyright notices and third-party terms remain in effect. When distributing modified binaries, provide the corresponding source, build instructions and required notices under the applicable licenses. Keep personal signing keys private.

[Telegram API](https://core.telegram.org/api) · [MTProto](https://core.telegram.org/mtproto) · [Nekogram website](https://nekogram.app) · [Upstream translations](https://neko.crowdin.com/nekogram)
