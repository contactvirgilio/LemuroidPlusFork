# Lemuroid Plus

A personal fork of [Lemuroid](https://github.com/Swordfish90/Lemuroid), the open-source Android emulator built on Libretro, tuned for small handhelds like the Retroid Pocket Classic.

Lemuroid Plus installs **next to** the original Lemuroid (app id `com.swordfish.lemuroid.plus`), so you can keep both.

## What's different from Lemuroid

### Library
- **No box art downloads.** Box art is never searched for or downloaded. Every game shows a clean tile with its initials.
- **Your own artwork (optional).** Turn on **Settings → Show artwork** and put one image per game (PNG, JPG or WEBP) in `Lemuroid/artwork`, named like the ROM: `Super Mario World (USA).png` for `Super Mario World (USA).sfc` (the title without tags, e.g. `Super Mario World.png`, also works). Images fill the tile, cropped evenly to keep their proportions; games without an image keep their colored tile.
- **Tiles match their system.** Each game tile is a solid block in the same color as its system on the Systems screen. Systems that share a card (Genesis/Sega CD, Neo Geo Pocket/Color, WonderSwan/Color, FBNeo/MAME) use a slightly darker shade for the second one.
- **Smaller tiles** (116dp instead of 144dp), so more games fit on small screens.
- **Just the game name** under each tile, on up to two lines. No system or publisher line.
- **Clean names.** Tags in brackets such as `(USA)`, `(World)`, `(Rev 1)` or `[!]` are hidden. Custom names you set are shown exactly as typed.
- **List or grid per console.** Inside a system, three buttons next to info and settings switch between a list, a small grid and a large grid. The choice is remembered.
- **Small or large tiles on Home and Favorites.** Two buttons in the top bar switch the tile size on both screens; the choice is remembered.
- **Home: Recent and Discover.** Home scrolls only up and down, with up to 12 recently played games and 12 Discover games (favorites live in their own tab). Discover picks a new set every day, the same all day: unplayed games first, one from as many different systems as possible, then played games once everything has been played.
- **Activity tab.** A simple play tracker: this week's play time, games played this week, the all-time total, a bar per day, and the most played games (top 5 this month, top 10 all time) and time per system, with a remembered This month / All time switch. A session counts once a game has been played for 5 minutes; games without one aren't listed. Time only counts while a game is on screen, and it stays on the device. It starts counting from this version.
- **Navigation sounds.** A short click when the selection moves with the D-pad or a controller, in the library and the in-game menu (never on touch or during play). **Settings → Navigation sounds** turns it off.
- **Search as you type.** Search matches the start of any word in a game's name, so `zel` finds The Legend of Zelda games and `zel link` narrows it down. Results are sorted by name.
- No custom artwork option.
- **Home screen mode.** **Settings → Home screen → Use Lemuroid Plus as home screen** lets the app open whenever you press Home, like a frontend. It is off until you choose it, and the same option lets you switch back. While it is the home screen, pressing Home during a game closes the game (with its auto save, like Quit) and shows the library.
- **Apps tab.** A tab next to Home, Favorites, Systems and Search lists the device's Android apps. By default it only appears while Lemuroid Plus is the home screen; **Settings → Home screen → Apps tab** (Automatic, Always show or Hide) changes that. Press and hold an app to hide it, and pick which apps appear in **Settings → Home screen → Hidden apps**.
- **PlayStation folders.** PlayStation games are found in a folder named `PSX`, `PS`, `PS1`, `PSOne` or `PlayStation` (any capitalization). Tap **Rescan** after renaming a folder.

### In game
- **In-game buttons** (top right of the game screen):
  - **Save state:** one tap saves a state into an empty slot, or over the oldest of the four; a card in the middle of the game shows which one.
  - **Mute:** turns the sound off and on.
  - **Fast-forward:** turns 2× speed on and off (yellow while on); the gamepad shortcut does the same. The sound is off while fast-forwarding and comes back afterwards, unless the game was muted.
  - **Filter:** a tiny screen with a number: 1 Sharp, 2 Smooth, 3 CRT, 4 LCD. Each tap switches to the next one and a card in the middle of the game shows the choice.
  - **Scaling:** a tiny screen with corner marks: 1 Fit (as large as fits), 2 Integer (every pixel the same size), 3 Integer −1 (one size smaller). Not shown for arcade and DOS.
  - Filter and scaling are remembered per system.
  - **Menu:** the last button opens the in-game menu, like the L1+R1 shortcut.
  - After 15 seconds the buttons fade to a faint outline so they don't distract; touching any of them brings them back (the tap still works).
  - Mute and fast-forward are no longer in the in-game menu.
- **No tilt sensor** option in the in-game menu or settings.
- **Arcade by folder.** Every `.zip` / `.7z` in a folder named like an arcade folder (`Arcade`, `MAME`, `FBNeo`, `FBN`, `FBA`, `Neo Geo`, `CPS1-3`, any capitalization, any depth) is listed as a game, whatever the set type (merged, split, non-merged). Known sets use the libretro database for the title and core (FBNeo by default, MAME 2003-Plus first in a `MAME…` folder); other sets use FBNeo with the title from a bundled arcade name list. BIOS sets such as `neogeo.zip` or `pgm.zip` are hidden. With "All files access", arcade games start from their own folder, so parent sets and BIOS zips next to them are found. Tap **Rescan** after updating.
- **All cores built in.** Every emulator core is inside the APK, so games start without an internet connection and nothing is downloaded on first play. The APK is built for 64-bit ARM devices (the Retroid Pocket line and most current handhelds and phones).
- **Second core for popular systems**, chosen in **Settings → Core selection** (the first one stays the default):

  | System | Default | Alternative |
  |---|---|---|
  | NES | FCEUmm | Mesen (most accurate) |
  | SNES | Snes9x | bsnes (more accurate, much heavier) |
  | Game Boy / Color | Gambatte | SameBoy |
  | Game Boy Advance | mGBA | gpSP (much lighter) |
  | Genesis / Mega Drive | Genesis Plus GX | PicoDrive (faster) |
  | PlayStation | PCSX ReARMed | SwanStation (needs a PlayStation BIOS such as `scph5501.bin` in `Lemuroid/bios`) |

  Save states only work with the core that made them; in-game saves carry over.
- **Paprium.** Paprium runs automatically on a special build of Genesis Plus GX that emulates its cartridge chip ([Genesis Plus GX PUNCHiUM](https://github.com/pav1388/Genesis-Plus-GX-PUNCHiUM) by pav1388, based on the "Project Little Man" Paprium work); every other Genesis game keeps the core you chose. Put the unzipped ROM (named with "Paprium", e.g. `Paprium.bin`) in your Genesis folder with the soundtrack (MP3, OGG or WAV) in a `paprium` folder right next to it, and allow "All files access" so the game can read its music. The game and its music are not included.
- **No DeSmuME notice.** The "switch to melonDS" message is gone; both DS cores stay available.

### Saves and backups
- **Lemuroid folder.** Saves, save states and state previews are kept in `Lemuroid/` on the main storage (`Lemuroid/saves`, `Lemuroid/states`, `Lemuroid/state-previews`), where any file manager can reach them. The app asks for "All files access" on first launch for this. Existing saves are moved there automatically. If you decline, saves stay in the app's private folder as before.
- **Settings kept after uninstalling.** `Lemuroid/settings` holds a copy of the app's settings (updated whenever you leave the library) and the Activity tab history. After a reinstall, the settings come back automatically as soon as "All files access" is allowed again; only the ROM folder has to be picked again.
- **BIOS folder.** Drop BIOS files into `Lemuroid/bios` (one folder for all systems, any file names) and tap **Rescan** in Settings. They are recognized by checksum, the same as BIOS files in the ROM folder, which still works too. **Settings → BIOS** shows what was detected.
- **Settings → Backup.**
  - **Export saves** writes all saves and states to one zip file, wherever you choose, with a live progress bar and file count while it runs.
  - **Import saves** takes one or more files from anywhere on the device:
    - a backup zip made by Export saves restores saves and states (after a confirmation);
    - `.sav` / `.srm` files from other emulators or flash carts are matched to games by name (`Pokemon Emerald (USA).sav` for `Pokemon Emerald (USA).gba`), and for any other name you pick the game from a searchable list.
  - Any in-game save that gets replaced is kept as `.srm.bak` in `Lemuroid/saves`, so an import can be undone.
- **Drop-in .sav files.** A `.sav` named like the ROM and placed in `Lemuroid/saves` is also picked up the next time the game starts (if it is newer than Lemuroid's own save), then renamed to `.sav.imported` so it only imports once.

## Install

1. Download **LemuroidPlus-latest.apk** from the **Latest test build** pre-release under **Releases** (updated on every change), or the APK attached to a published release. Each **Actions** run also has a **lemuroid-plus-apk** zip.
2. Copy the APK to the device and open it with a file manager. Allow "install unknown apps" if Android asks.
3. On first launch, tap **Allow** and turn on "Allow access to manage all files" so saves go to the `Lemuroid` folder.
4. Pick your ROM folder in **Settings**. All emulator cores are already included.

## Build

Every push to `main` builds the APK on GitHub Actions. To build by hand, open **Actions → Build Lemuroid Plus APK → Run workflow**.

To publish a release with the APK attached: open **Releases → Draft a new release**, create a tag such as `v1.0`, add notes and press **Publish release**. The workflow builds the APK and attaches it to the release a few minutes later.

To build locally (JDK 17 and the Android SDK required):

```bash
git clone --recurse-submodules https://github.com/contactvirgilio/LemuroidPlusFork
cd LemuroidPlusFork
./gradlew assembleFreeBundleRelease
```

The extra cores (bsnes, Mesen, SameBoy, gpSP, PicoDrive, SwanStation) and the PPSSPP assets are not in the repo: the release workflow downloads them into `lemuroid-app/src/bundle/` before building (see `.github/workflows/build.yml`), so do the same for a local build. `assembleFreeDynamicRelease` still builds the small APK that downloads cores on demand.

The APK ends up in `lemuroid-app/build/outputs/apk/freeBundle/release/`. It is signed with `release.jks` if present, otherwise with the debug key included in this repo. Keep using the same key so updates install over the previous version.

## Supported systems

Atari 2600, Atari 7800, Atari Lynx, NES, SNES, Game Boy, Game Boy Color, Game Boy Advance, Sega Genesis / Mega Drive, Sega CD, Master System, Game Gear, Nintendo 64, PlayStation, PSP, Arcade (FinalBurn Neo, MAME 2003-Plus), Nintendo DS, PC Engine, Neo Geo Pocket / Color, WonderSwan / Color, DOS and Nintendo 3DS, using the same Libretro cores as Lemuroid.

## Credits and license

All the real work is [Lemuroid](https://github.com/Swordfish90/Lemuroid) by Filippo Scognamiglio and its contributors, built on [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) and the [Libretro](https://www.libretro.com/) cores. If you enjoy it, consider supporting the original project.

GameCube runs on [Dolphin](https://dolphin-emu.org/) by the Dolphin team (GPL-2.0-or-later), through its [libretro port](https://github.com/libretro/dolphin); its `Sys` data folder ships with the app.

PS2 game patches come from the [PCSX2 patches](https://github.com/PCSX2/pcsx2_patches) project.

The Pixel library style uses the [Pixelify Sans](https://github.com/eifetx/Pixelify-Sans) font by The Pixelify Sans Project Authors (SIL Open Font License 1.1, copy in `assets/licenses`). Its look is our own take on the Analogue OS menu style; no art from Analogue or any theme is used.

The optional Adreno GPU driver is [ARMSX2 Turnip](https://github.com/bmdhacks/armsx2-turnip) by bmdhacks for the [ARMSX2](https://github.com/ARMSX2/ARMSX2) project, built from [Mesa](https://mesa3d.org/) (MIT), loaded with [libadrenotools](https://github.com/bylaws/libadrenotools) by Billy Laws (BSD-2-Clause).

The arcade title list (`arcade_map.txt`) comes from [Cannoli](https://github.com/CannoliHQ/cannoli), also GPL-3.0.

Lemuroid Plus is distributed under the same license, the GNU General Public License v3.0. See [COPYING](COPYING).
