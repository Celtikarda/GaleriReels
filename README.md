# GaleriReels

[🇹🇷 Türkçe](README.tr.md)

I had hundreds of videos piling up on my phone and never looked at most of them again. GaleriReels
lets you scroll through your gallery videos one after another, like Reels. It also makes it easy to
delete the ones you don't want along the way.

It runs on 64-bit phones with Android 8.0 or newer. Cleanup, delete mode and the trash need Android
11 or newer, because Android added the trash in version 11. You can download the APK from the
[Releases](../../releases) page. It installs over the previous version and keeps your data.

<p>
  <img src="docs/ekran/en/home.jpg" width="19%" alt="Home screen">
  <img src="docs/ekran/en/most-replayed.jpg" width="19%" alt="Most replayed">
  <img src="docs/ekran/en/player.jpg" width="19%" alt="Player">
  <img src="docs/ekran/en/lists.jpg" width="19%" alt="Lists">
  <img src="docs/ekran/en/cleanup.jpg" width="19%" alt="Cleanup mode">
</p>

<sub>The videos in the screenshots are free stock clips from Mixkit.</sub>

## What it does

- Scroll through videos, photos or both in full screen. You can browse folder by folder or month by
  month.
- Double tap to like. The app counts how many times you liked and watched each video.
- The player looks like a film reel: the top shows where you are (like 0214 / 1284), the bottom
  shows the date it was shot and how many times you've watched it. The progress bar is a segmented
  strip that shows a preview frame while you drag.
- Hold the edge for 2x speed, landscape full screen, resume where you left off, frame-by-frame
  stepping, A-B repeat.
- Quiet videos can go up to 200% volume. There is also volume leveling, so a loud video and a
  whispering one end up at the same level.
- Cleanup: videos you never watched and that take up a lot of space come first. Swipe left to mark
  them and delete everything at once at the end. It also finds duplicates, videos shorter than 3
  seconds, screenshots, files from WhatsApp and blurry photos. Deleted files stay in the trash for 30
  days.
- Delete mode: open it from the three-dot menu while watching any folder, and mark and delete right
  there without going to Cleanup.
- Your own lists (like in VLC): "Add to list" from the three-dot menu while watching, the lists are in
  the Lists tab at the bottom.
- Search (file, folder or year) and sorting: newest, oldest, largest, longest, most watched.
- Videos you liked never show up in Cleanup.
- Every month you get a recap of what you watched most, and you can share it as a story.
- Hidden folders (optionally behind a PIN or fingerprint), trimming, sleep timer, picture-in-picture.
- Large videos the phone can't decode are played with VLC.
- A short intro shows the gestures the first time you open the app.
- English and Turkish.

Your data (likes, view counts) stays on the phone and in a folder you choose. The app only goes
online to ask GitHub whether there is a new version, and you can turn that off in Settings.

## Which phone it's tested on

I test every version on my own phone, the 4G model of the vivo V50 Lite (V2441), and measure
smoothness there with a release build. It's a mid-range phone: Snapdragon 685, 8 GB RAM, 6.77 inch
1080x2392 AMOLED screen (120 Hz), 6500 mAh battery, Android 15 (Funtouch OS 15). The 5G model with
the same name has a different chip and I haven't tried it.

This phone's hardware decodes H.264, HEVC and VP9 up to 1920x1088 and has no AV1 support. Its own
camera records at most 1080p 30 fps. Anything bigger (1440p, 4K, vertical 1440x1600 60 fps edits)
and AV1 webm files switch to VLC automatically and still play. They just take a bit longer to open
the first time. On a stronger phone these videos open directly with the hardware decoder.

## What's next

- People asked for an iPhone version, but there isn't one for now. Apple charges a yearly developer
  fee, and most of the code would have to be rewritten.

Changes in every version are in [CHANGELOG.md](CHANGELOG.md) (Turkish). For bugs or ideas, use the
[Issues](../../issues) page. Build instructions are in [GELISTIRME.md](GELISTIRME.md) (Turkish).

Written with Kotlin, Jetpack Compose, Media3 ExoPlayer, libVLC and Coil. I use
[Claude Code](https://claude.com/claude-code) while developing it. Licensed under GPL-3.0.
