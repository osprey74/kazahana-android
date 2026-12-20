[日本語](README.ja.md)

# Kazahana for Android

**A lightweight Bluesky client for Android**

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## Overview

Kazahana for Android is a native Bluesky client built with Kotlin and Jetpack Compose.
It brings the same lightweight, fast, and simple experience as the [desktop version](https://github.com/osprey74/kazahana) to Android devices.

## Philosophy

Kazahana is designed as a **lightweight companion app** — not a full-featured standalone replacement for the official Bluesky web client.

- **Daily essentials in Kazahana** — Timeline browsing, posting, notifications, search (with history), feed management, DMs, and other frequently used operations.
- **Configuration via Bluesky web** — Account management, block/mute list management, and other administrative tasks are left to [bsky.app](https://bsky.app/).

## Features

- **Timeline** — Home timeline with pull-to-refresh, infinite scroll, feed/list switching, and OP thread numbering badges (e.g. 2/3)
- **Posting** — Text, images (with ALT text), video (checked against the 10-minute / 300MB limits before upload), reply, quote repost, quote list sorting (top / latest), save or copy a post as an image, thread gate / post gate
- **Rich text** — Mentions, URLs, and hashtags with automatic facet generation, plus a hashtag long-press menu (post with tag / copy tag)
- **Media** — Image grid, fullscreen lightbox with pinch-zoom, ALT text for images and videos (badge + caption, shown in quotes and notifications too), video playback (HLS)
- **Link cards** — OGP metadata preview for shared URLs, plus Standard Site extended cards (publication, author, reading time, publish date)
- **Notifications** — Notification list with unread badge, background polling
- **Profile** — User profile with tabs (posts / replies / media / likes / starter packs), follow / unfollow, pronouns, profile links (display only), open in Bluesky web, and profile QR code sharing (copy / share / save)
- **Search** — Posts and users, with search history (save / delete / clear)
- **Feed management** — Custom feeds and lists with show/hide toggle and reorder
- **Direct messages & group chat** — Conversation list (searchable by name, handle or group name), send/receive, reactions, and group chats (create, invite links, member management, join request approval, lock, privacy settings)
- **Moderation** — Content labels, filtering, blur, and reporting
- **BSAF support** — Structured alert feed with bot badge and severity color border
- **Evacuation Assist** — Surfaces the nearest Designated Emergency Evacuation Sites (GSI data, bundled for offline use) in response to JMA weather warning levels (bsaf-kikikuru-bot). Persistent banner, OS maps navigation hand-off, and a simple compass navigator. Optional feature (off by default)
- **Sharing** — Share sheet integration (Intent Filter) and deep links (App Links)
- **Multi-account** — Account picker, in-app switcher, per-account feed settings
- **Settings** — Theme (light / dark / system), via label toggle, support section (Ko-fi)
- **i18n** — 11 languages (EN, JA, DE, ES, FR, ID, KO, PT, RU, ZH-CN, ZH-TW)

## Tech Stack

| Technology | Purpose |
|------------|---------|
| [Kotlin](https://kotlinlang.org/) | Programming language |
| [Jetpack Compose](https://developer.android.com/develop/ui/compose) | UI framework |
| [AT Protocol](https://atproto.com/) | Bluesky API |

## Requirements

- Android 10 (API 29)+
- Android Studio Ladybug (2024.2) or later

## Development

```bash
# Clone the repository
git clone https://github.com/osprey74/kazahana-android.git

# Open in Android Studio
# File > Open > select the kazahana-android directory
```

## Related Projects

- [kazahana](https://github.com/osprey74/kazahana) — Desktop version (Windows / macOS)
- [kazahana-ios](https://github.com/osprey74/kazahana-ios) — iOS version
- [BSAF Protocol](https://github.com/osprey74/bsaf-protocol) — Bluesky Structured Alert Feed specification

## License

[MIT License](LICENSE)
