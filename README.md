# RomMDroid

A retro game launcher for Android phones, tablets, Android TV and gaming handhelds.
It plays games stored on the device and games from a [RomM](https://github.com/rommapp/romm) server,
running them inside the app with libretro emulator cores.

![Home screen](docs/screenshots/01_home.png)

## Install

1. Download **`release/RomMDroid.apk`** from this repository (or the `RomMDroid-apk` artifact of the latest *Build APK* GitHub Actions run).
2. On your Android device, open the file and allow "Install unknown apps" for your browser / file manager when asked.
3. Open **RomMDroid** and follow the two setup steps:
   - **Add ROM folder** – pick the folder that holds your games. Sub-folders named after a system (`gb`, `gba`, `megadrive`, `psx`, `nds`…) are recognised, and the file extension is used otherwise.
   - **RomM server (optional)** – enter the address (e.g. `http://192.168.1.20:8080`), username and password, tap **Test**, then **Save**.

Requires Android 7.0 or later. 64-bit ARM devices get the best core selection.

## Features

- **Two sources, one shelf** – local folders (via the system folder picker, no broad storage permission) and RomM (platforms, covers, summaries, downloads on demand).
- **Artwork & info from RomM, automatically** – every sync pulls cover art, descriptions, year, genres, developer/publisher, players, rating and screenshots from RomM, and saves the covers on the device so the shelf looks complete offline. Games in your **local folders** get the same artwork and info when they match a RomM entry (same file name, same name without region tags, or the same CRC32 for cartridge games). Settings → *Artwork & info from RomM* has on/off switches, Wi-Fi only, *Sync now* and *Re-download*.
- **Downloads stay on the device** – games downloaded from RomM count as *On device*, show up first in the **On this device** row on Home (tap *On device* or *All ›* for the full list) and under the *On device* filter of each system, and play without a connection.
- **RetroAchievements** – sign in with your username and Web API key (retroachievements.org → Settings → Keys) in **Settings → RetroAchievements**. Home shows your points and mastered games, game covers get a trophy badge with your progress, and each game's page lists every achievement with its badge, points and unlock date (hardcore unlocks are marked). Games from RomM use RomM's RetroAchievements link; games in your folders are identified from the ROM using RetroAchievements' own hashing rules (cartridge systems and Nintendo DS; disc games need RomM). RomMDroid shows progress; achievements are earned in an emulator with RetroAchievements support, such as RetroArch via *Other app*.
- **Play in RetroArch** (like ES-DE) – with the RetroArch app installed, *Play in RetroArch* on a game (or *Settings → RetroArch → Play all games in RetroArch*) starts the game directly in RetroArch with the right core. RetroArch is approved by RetroAchievements, so achievements unlock there with its own pop-ups and count on your profile; RomMDroid refreshes your progress when you return. One-time setup in RetroArch: allow "All files access", sign in under Settings → Achievements, and download the cores (listed in RomMDroid's settings). Games from RomM are copied to `Download/RomMDroid` so RetroArch can read them.
- **Two screens** (AYN Thor, or an external display) – *Settings → Screens* chooses whether games open on the main or the second screen (built-in emulator, RetroArch and other apps). Nintendo DS and 3DS use both: top screen on one display, touch screen on the other (with a swap option).
- **Favourites & To Play** – heart or bookmark any game from its page; both lists sit on Home and have their own screens with *Add games* (search, filter by system, tick several at once) and a pencil for removing games. Listed games show a small heart or bookmark on their cover. Lists are stored on the device.
- **Reliable downloads** – downloads from RomM retry automatically and resume from where they stopped (HTTP range requests), keep running with the screen off or in another app (progress notification), and can be resumed or cancelled from the game page.
- **Arrange Home** – tap a Home section's title to collapse or expand it; its ⋮ menu moves it or removes it from Home. *Settings → Home screen → Arrange Home screen* reorders every section, shows or removes it, and brings removed ones back.
- **Built-in emulation** – the emulator core for a system is downloaded from the official libretro buildbot the first time you play it, and kept for next time.
- **Touch controls** styled per system (Game Boy, Mega Drive 6-button, PlayStation shapes, DS, N64 analog stick…):
  - fade out after **10 seconds** without touches (Settings → Touch controls: Never/5/10/15/30 s); any touch brings them back,
  - can be hidden by hand with the eye button at the top of the screen,
  - adjustable opacity, size and vibration.
- **Physical controllers** – Bluetooth/USB pads work automatically, and the touch controls hide the moment you use one. Up to 4 players. **Select + Start** or the **Home/Mode** button opens the in-game menu. Face buttons map by position by default (switchable to "by label").
- **In-game menu** – 3 save-state slots, automatic resume, fast-forward, screen filters (sharp, CRT scanlines, LCD, smooth), restart.
- **External emulators** – any system can be switched to open games in another installed app (e.g. Azahar for 3DS) in Settings → Emulators.
- **Works with a D-pad** – everything is focusable for TV remotes and controllers; L1/R1 switch tabs. Appears in the Android TV launcher.

## Updates

RomMDroid updates itself. Every time it opens it checks this repository's GitHub Releases, and when a newer version is out it asks **Update now** or **Later**. Update now downloads the APK in the app and Android installs it over the current one; settings, saves and downloads are kept. Later hides the prompt until the next launch (a banner on Home stays as a reminder). Turn launch checks off, or check by hand, in **Settings → App updates**.

- The first time, Android asks you to allow RomMDroid to "install unknown apps". The banner opens that setting for you.
- On Android 12 and later, once RomMDroid has installed an update itself, later updates usually install without a prompt. Older Android versions show a quick confirmation each time.

### Publishing an update

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, and write what changed in `docs/release-notes/vX.Y.Z.md` (shown in the app's update screen).
2. Commit and push to the main branch. That's it: the *Build APK* workflow sees a version with no release yet and publishes it.
   You can also publish by hand: Actions → *Build APK* → *Run workflow* with **Publish** ticked, creating a release `vX.Y.Z` on GitHub, or pushing a tag `vX.Y.Z`.
3. The workflow builds and signs the APK, checks it (including that `versionCode` is higher than the last release's), and publishes it. Installed apps offer the update the next time they open.

The tag must match `versionName` (the workflow refuses otherwise), and releases must be signed with the same key (`keystore/rommdroid.jks`) or Android rejects the update. To point the updater at a different repository, build with `-PupdateRepo=owner/name`.

## Supported systems

| System | Core | Files |
| --- | --- | --- |
| Sega Master System / Game Gear | Genesis Plus GX | .sms .gg |
| Sega Mega Drive / Genesis | Genesis Plus GX | .md .gen .smd .bin |
| Sega Mega-CD | Genesis Plus GX (BIOS needed) | .cue .chd .iso |
| Sega 32X | PicoDrive | .32x |
| Game Boy / Game Boy Color | Gambatte | .gb .gbc |
| Game Boy Advance | mGBA | .gba |
| Nintendo DS | melonDS | .nds |
| Nintendo 3DS | Citra (needs OpenGL ES 3.2, decrypted games) | .3ds .cci .cxi .3dsx |
| PlayStation | PCSX ReARMed | .cue .chd .pbp .m3u .iso |
| NES / SNES / N64 | FCEUmm / Snes9x / Mupen64Plus-Next | .nes .sfc .smc .z64 .n64 |
| PC Engine, Neo Geo Pocket, WonderSwan, Lynx, Atari 2600 | Mednafen / Handy / Stella | |
| GameCube / Wii | Dolphin app | .rvz .gcz .iso .wbfs … |
| PlayStation 2 | NetherSX2 app | .iso .chd … |
| PlayStation 3 | aPS3e app | .iso |
| PSP | PPSSPP app | .iso .cso |
| Dreamcast | Flycast or Redream app | .chd .gdi .cdi |
| Saturn | Yaba Sanshiro 2 app | .chd .cue |
| Switch / Wii U | Kenji-NX / Cemu app | .nsp .xci / .wua .wux |
| Anything else on your RomM server | the app you pick in "Open with" | |

Systems in the lower part of the table open in their own emulator app, started the same way ES-DE starts it. Every system on your RomM server shows up, including ones RomMDroid has never heard of.

Zipped single games are extracted automatically. BIOS files can be imported in **Settings → BIOS files**, or downloaded straight from your RomM server (upload them in RomM under a system's Firmware). With "Download a system's BIOS automatically before playing" on, RomMDroid fetches any missing BIOS when you start a game. "Save to Downloads" copies them to `Download/RomMDroid/BIOS` for RetroArch and other emulator apps. To use a particular BIOS, open the system's page (PlayStation, Mega-CD, GBA, GB/GBC, Lynx) or a single game's page and pick one under **BIOS**; a game's pick overrides its system's.

**Dual screens (AYN Thor and similar):** while you browse, the second screen shows the selected game's screenshots, achievements and details, or the selected system's info and BIOS files. Switch it off in Settings → Screens.

## Building

```bash
./gradlew :app:assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. Screens can be re-rendered without a device:

```bash
./gradlew :app:testDebugUnitTest
```

which writes PNGs of every screen to `docs/screenshots/`.

### Signing

Release builds are signed with `keystore/rommdroid.jks` (password `rommdroid`), committed so that every build can update the previous install.
Because this repository is public, anyone could sign an APK with that key. To use your own, create `keystore.properties` in the project root:

```properties
storeFile=/path/to/your.jks
storePassword=...
keyAlias=...
keyPassword=...
```

(an APK signed with a different key needs the old app uninstalled first).

## Credits

- Emulation: [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) and the libretro core authors.
- Fonts: Press Start 2P and Silkscreen (SIL Open Font License, see `docs/FONT-LICENSE-OFL.txt`); Nunito for controller lettering (SIL OFL, see `docs/FONT-LICENSE-NUNITO-OFL.txt`).
- No games or BIOS files are included.
