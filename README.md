<div align="center">

# GaleriReels

**Watch your phone's gallery videos like Reels — and clean up the ones you don't want along the way.**

[![Latest release](https://img.shields.io/github/v/release/Celtikarda/GaleriReels?style=for-the-badge&label=Release&color=e85d3f)](https://github.com/Celtikarda/GaleriReels/releases/latest)
[![Total downloads](https://img.shields.io/github/downloads/Celtikarda/GaleriReels/total?style=for-the-badge&label=Downloads&color=2b7fff)](https://github.com/Celtikarda/GaleriReels/releases)
[![License](https://img.shields.io/github/license/Celtikarda/GaleriReels?style=for-the-badge&label=License&color=2da44e)](LICENSE)
![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white)

**[Download APK](https://github.com/Celtikarda/GaleriReels/releases/latest)** · **🇬🇧 English** · [🇹🇷 Türkçe](README.tr.md) · [Changelog](CHANGELOG.md) · [Issues](../../issues)

<br>

<p>
  <img src="docs/ekran/en/home.jpg" width="19%" alt="Home screen">
  <img src="docs/ekran/en/most-replayed.jpg" width="19%" alt="Most replayed">
  <img src="docs/ekran/en/player.jpg" width="19%" alt="Player">
  <img src="docs/ekran/en/lists.jpg" width="19%" alt="Lists">
  <img src="docs/ekran/en/cleanup.jpg" width="19%" alt="Cleanup mode">
</p>

<sub>Videos in the screenshots are free stock clips from Mixkit.</sub>

</div>

---

I had hundreds of videos piling up on my phone and never looked at most of them again. **GaleriReels** turns your gallery into a full-screen vertical feed so you actually watch your clips—and delete the junk effortlessly while you scroll.

## Highlights

- **Full-screen feed:** Scroll through videos, photos, or both—folder by folder or month by month.
- **Film-reel player:** Shows your position (`0214 / 1284`), shoot date, watch count, and a segmented progress strip with frame previews while scrubbing.
- **Playback controls:** Hold the edge for 2x speed, landscape fullscreen, resume where you left off, frame-by-frame stepping, A-B repeat, sleep timer, and picture-in-picture.
- **Audio boost & leveling:** Push quiet clips up to 200% volume and level loud/quiet videos automatically.
- **Smart Cleanup (Android 11+):** Surfaces unwatched, large videos first—swipe left to mark, delete in one batch. Also detects duplicates, clips under 3 seconds, screenshots, WhatsApp media, and blurry photos. Liked videos never appear in Cleanup; deleted files stay in the system trash for 30 days.
- **Lists, search & recaps:** Create custom playlists, search by file/folder/year, hide folders behind PIN/biometrics, trim clips, get a daily 10-clip reel, and share monthly watch recaps.
- **Plays anything:** High-resolution (1440p/4K) or AV1 videos your phone's hardware decoder can't open automatically fall back to **libVLC**.
- **Languages:** English and Turkish.

## Download & Install

Grab the APK from **[Releases](https://github.com/Celtikarda/GaleriReels/releases/latest)**. Updates install right over your previous version without losing data.

| APK | Which phone? |
|---|---|
| **`arm64-v8a`** | Most modern Android phones *(try this first)* |
| **`armeabi-v7a`** | Older or 32-bit devices |

- **Requirements:** Android 8.0+ *(Cleanup, Delete mode, and 30-day Trash require Android 11+).*
- **Privacy:** Likes, watch counts, and lists stay locally on your phone in a folder you pick. The only network request is an optional GitHub update check (can be disabled in Settings).

<details>
<summary><strong>Test device, hardware notes & what's next</strong></summary>

<br>

- **Tested on:** vivo V50 Lite 4G (`V2441`, Snapdragon 685, 8 GB RAM, 120 Hz AMOLED, Android 15). Smoothness is measured with release builds on this device. Clips above 1080p or AV1 fall back to libVLC automatically on this chip and play smoothly; stronger phones decode them directly in hardware.
- **iOS version?** Not planned for now (Apple's yearly developer fee + full rewrite).
- **Tech stack:** Kotlin, Jetpack Compose, Media3 ExoPlayer, libVLC, Coil. Built with [Claude Code](https://claude.com/claude-code). Build instructions: [GELISTIRME.md](GELISTIRME.md).

</details>

---

Licensed under [GPL-3.0](LICENSE).
