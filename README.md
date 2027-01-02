<p align="center">
  <img src=".github/readme/banner.jpg" alt="Duke Nukem: Time to Kill - Overkill. A street at night under a lamp, captured in this build." width="100%">
</p>

# Duke Nukem: Time to Kill - Overkill

<p align="center">
  <img src="https://img.shields.io/badge/platform-Windows-0078d4" alt="Platform: Windows">
  <img src="https://img.shields.io/badge/platform-Linux-2b7bb9" alt="Platform: Linux">
  <img src="https://img.shields.io/badge/platform-Android-3ddc84" alt="Platform: Android">
  <img src="https://img.shields.io/badge/disc-SLUS--00583%20(USA)-555" alt="Disc: SLUS-00583 (USA)">
</p>

> **Overkill is a separate fork** of
> [Duke Nukem: Time to Kill - Recompiled](https://github.com/MusicMonsterMod/duke-nukem-time-to-kill-recomp)
> by MusicMonsterMod. It is not the original project and is not supported by
> its author. It has its own
> [releases](https://github.com/banorz/duke-nukem-ttk-overkill/releases) and its
> own [bug reports](https://github.com/banorz/duke-nukem-ttk-overkill/issues):
> if something breaks in Overkill, report it here, not there.

**Duke's 1998 PlayStation adventure is a PC game now.** First or third person,
mouse aim or gamepad, widescreen, up to 240 frames a second, with dynamic
lighting, a jetpack and a level map.

It is not an emulator. The game is rebuilt from your own disc into a native
program, with a renderer, controls, cameras and menus written for it on top.

**No game data is included.** You need your own USA disc, SLUS-00583. The
European disc (SLES-01515) is a different release and will not work.

[Controls](#controls) | [Graphics options](#graphics-options) | [Build it](#build-it-yourself) | [Game manual](GAME_MANUAL.md) | [Status](documentation/00-status.md) | [Job board](MODERNIZATION_JOBS.md) | [Documentation](documentation/README.md)

## Controls

| Key | What it does |
| --- | --- |
| **W A S D** and mouse | Move and look |
| **Left click** | Fire |
| **Space** / **Ctrl** | Jump / crouch |
| **Shift** / **Caps Lock** | Hold to run / always run |
| **E** | Use / mantle |
| **Q** | Kick |
| **1** to **0** | Weapons |
| **P** | First person or third person |
| **H** | Change the third-person camera |
| **J** | Jetpack |
| **Tab** | Map |
| **F6** / **F9** | Quick save / quick load |
| **Esc** | Pause |

To see or change every key, open **OPTIONS > CONTROLS > KEY BINDINGS** in the
game. Controllers work too, and have their own list there.

## This fork

This is a fork of
[MusicMonsterMod/duke-nukem-time-to-kill-recomp](https://github.com/MusicMonsterMod/duke-nukem-time-to-kill-recomp).
The port itself, everything from [What we did to Duke](#what-we-did-to-duke)
on, is MusicMonsterMod's work; thank you for it, and for publishing it. The fork lives on the `main` branch
(`upstream-main` is the original's, as it was when the fork began) and adds:

- **A native Windows build** with MinGW-w64 (MSYS2), no WSL.
- **One renderer on several graphics devices**: OpenGL, Direct3D 12 and
  Vulkan. On Windows the device runs in its own process, `psx-gl-server.exe`.
- **An Android port** (ARM64 and x86_64, Vulkan) with configurable touch
  controls. Experimental: little tested on real phones. It runs at the
  original 30 pictures a second by default. FRAME RATE 60 can be chosen on the
  first screen. On the one phone tried (Pixel 10) it holds with the Balanced
  and Pretty graphics (internal scale 2x and 3x) and not with Ultra (4x),
  where the graphics processor cannot draw 60 pictures a second: the game
  then runs slow. Even where it holds, the pictures are not evenly spaced.
- **A launch panel** to pick the graphics device and the disc image.
- **New graphics effects**: reflections on floors and water, glints and halos
  from lamps, soft live shadows, bloom and more, each with its own switch. See
  [Graphics options](#graphics-options). Character shadows no longer show where
  their parts overlap.
- **Sound options**, under OPTIONS > SOUND: REVERB echoes by the place (street,
  room, hall, under water), HD SOUND plays sounds with clearer highs.
- **Short loads**: they run at the computer's speed, not the console's. In one
  test a load went from about 7 seconds to about 2. `PSX_TURBO_LOADS=0` in the
  environment brings the console's speed back.
- **A steady game speed**: when the graphics card is busy, fewer pictures are
  shown instead of the game slowing down.
- **Options that apply at once**; only RESOLUTION waits for the next start.

It also makes choices the original does not: Vanilla mode and the software
renderer row are no longer offered to players (the original repository has them),
and Linux has not been re-tested since these changes. Framework changes are in
`recomp/patches/time-to-kill-windows.patch`. Licenses are unchanged; see
[Credits](#credits). PSXRecomp is PolyForm Noncommercial, so this fork is
non-commercial as well. As in the original, **no game data is included**.

### Graphics options

All in **OPTIONS > DISPLAY**, and all change the picture at once.

| Option | What it does | Values (default in bold) |
| --- | --- | --- |
| REFLECTIONS | Floors mirror what is in the picture, more at a low angle and only where the floor looks like it shines | OFF, **ON** |
| WATER | Water mirrors what is in the picture, and ripples | ORIGINAL, **REFLECTIVE** |
| LIGHT GLINTS | Lamps in sight glint on floors and walls that shine | OFF, **ON** |
| LIGHT HALOS | A glow in the air around lamps in sight, fire and shots | OFF, **ON** |
| CONTACT SHADOWS | Short shadows where things meet the ground and the walls | OFF, **ON** |
| BLOOM | Light spills around neon, fire and muzzle flashes | OFF, SOFT, NORMAL, **STRONG** |
| LIVE SHADOWS | Shadows from blasts and flickering lamps. SOFT is crisp near what casts the shadow and blurs with distance | SOFT, SIMPLE, OFF (set by GRAPHICS) |
| AMBIENT OCCLUSION | Soft shade in corners and where things meet | **OFF**, ON |
| HAZE | Far things fade into the sky or the dark | **OFF**, ON |
| MOTION BLUR | The world smears a little when the view turns fast; Duke stays sharp | **OFF**, ON |
| COLOR | The tone of the picture; BRIGHT lifts the dark end | **ORIGINAL**, VIVID, FILM, BRIGHT |
| ANTIALIASING | Smooths jagged edges (FXAA) | **OFF**, ON |
| TEXTURE FILTER | DOUBLE makes the texture pixels twice as fine without blurring them; SHARP cleans their edges; SMOOTH blurs | **NEAREST**, DOUBLE, SHARP, SMOOTH |
| CRT FILTER | Scan lines and phosphor stripes of a 1998 television | **OFF**, FLAT, CURVED |

Good to know:

- **GRAPHICS** (SIMPLE to ULTRA) sets resolution, lighting, live shadows and
  draw distance. It leaves the other rows of this table as they are, so if the
  game is heavy for your graphics card, turn those off one by one.
- Glints and halos need **LIGHTING** on ENHANCED or RELIT, live shadows need
  RELIT, and all three need the POLYMORPH renderer.
- Reflections can only show what is already in the picture: something behind
  the camera or off the edge is not mirrored.
- With MOTION BLUR on, enemies smear along with the world.
- Health, ammo and on-screen messages are left out of these effects: they do
  not smear, glow or reflect. ANTIALIASING and CRT FILTER do cover them.
- These effects were checked on Windows. They have not been tried on Android
  or Linux.

## What we did to Duke

The project started on September 27, 2026 with one goal: Time to Kill on a PC,
built from the disc, without emulating it. The first level ran within days.
Then it got out of hand:

- **Modern controls.** WASD moves Duke relative to the camera, the mouse turns
  the camera, and aiming is independent of both. Full controller support. Run
  mode on Caps Lock, Duke 3D-style weapon and item keys, a quick kick, an
  inventory switcher.
- **First person.** A complete eye view with Duke's own arms and legs, weapons
  framed to the crosshair, hands that reach for switches, ladders and ledges,
  and first-person swimming, climbing and jetpack flight.
- **A new third-person camera.** An orbiting camera that stays out of walls,
  shoulder and distance options, free look on the middle mouse button.
- **High frame rates.** The game still thinks at its own pace, but the picture
  is redrawn for every display refresh, up to 240 a second, with the newest
  mouse look in every frame.
- **Polymorph, our own renderer.** Every wall, prop and character goes through
  one geometry path at every distance, the PC decides what is in view for a
  longer draw distance, and frames nobody sees are never drawn. It switches
  live with the original's renderer, mid-level, from the options.
- **Lighting.** ENHANCED and RELIT lighting: street lamps, fire, lava, muzzle
  flashes and explosions light the level, with live shadows and glows.
- **Traversal.** Mantling, crouching, modern ladders, swimming at your own
  pace, wall backflips, and a jetpack that flies like Duke 3D's.
- **A level map on Tab.** A Duke 3D-style automap, new to Time to Kill: lines
  over the view, or the full textured map. It shows rooms above and below
  story by story, fills in as you explore, and zooms on - and =.
- **Menus of our own.** Title, pause, options, death and statistics pages,
  redrawn by the port and answering at once.
- **Things the disc was hiding.** A level atlas mapped every room of every
  level. It turned up 132 unused audio files and two unfinished levels that
  never made the game. One of them is Commando Duke's own map; until now his
  costume was only known from multiplayer. We may return to both levels after
  release.
- **Extras.** Duke 3D-style security monitors, the classic
  cheats, a console with level select and item spawning, and a playable saloon
  piano.

More than 700 jobs are finished. The [job board](MODERNIZATION_JOBS.md) has
every one, with what was done and how it was checked.

## See it running

Every picture is from this build, at 1024x576.

<p align="center"><img src=".github/readme/light-lava.jpg" alt="First person in the GOLD AND GUNS mine: the lava pit lights the walls and ceiling"></p>
<p align="center"><em>RELIT lighting in first person: the lava pit lights the mine in GOLD AND GUNS.</em></p>

| First person | Third person |
| --- | --- |
| ![First person: Los Angeles at night, the street lamps lit](.github/readme/fp-1.jpg) | ![Third person: Duke in the Rome arena under fire](.github/readme/tp-1.jpg) |
| ![First person: a temple in Ancient Rome](.github/readme/fp-2.jpg) | ![Third person: an Old West street at sunset](.github/readme/tp-2.jpg) |

### Four eras, four outfits

| Los Angeles | The Old West | Medieval | Ancient Rome |
| :---: | :---: | :---: | :---: |
| ![Duke in Los Angeles](.github/readme/duke-la.jpg) | ![Duke in the Old West](.github/readme/duke-west.jpg) | ![Duke in the Middle Ages](.github/readme/duke-medieval.jpg) | ![Duke in Ancient Rome](.github/readme/duke-rome.jpg) |

### Original art

Drawn for this project in Time to Kill's style: ammo counters, animated for
the Crossbow, Desert Eagle, Energy Weapon, Laser Gatling and Freezer, and
mission-item and gadget icons.

<p align="center"><img src=".github/readme/original-art.gif" alt="Ammo counters for the Crossbow, Desert Eagle, Shotgun, Energy Weapon, Laser Gatling, Freezer, RPG and Dynamite, above an energy crystal, three Family Jewels, the skeleton key, a keycard, the medkit and the invincibility icon"></p>

## The way you remember it, or the way we play it

This fork has Modernized only. The table shows what it changes from the
original game; Vanilla mode is in the original repository.

| | Vanilla | Modernized |
| --- | --- | --- |
| Controls | The original PlayStation layout | WASD, mouse camera and independent aiming; full controller support |
| View | The original third-person camera | Third person, or first person with Duke's own arms and legs |
| Display | 4:3, about 30 pictures a second | Widescreen up to 21:9, up to 4x resolution, a new picture every display refresh up to 240 |
| Graphics | The original look | GRAPHICS picks SIMPLE to ULTRA for your graphics card; ENHANCED or RELIT lighting; longer draw distance |
| Extras | None | Duke 3D-style keys, mantling, quick kick, level map, console |

## Build it yourself

Nothing here runs without your own disc: the program is made by recompiling
it, so there are no ready-made downloads. One step does everything: it checks
the compiler, makes a Python environment, recompiles the disc and writes a
launcher.

```bash
git clone --recurse-submodules https://github.com/banorz/duke-nukem-ttk-overkill.git
cd duke-nukem-ttk-overkill
```

**Windows.** Install Python 3.11 or newer and [MSYS2](https://www.msys2.org),
then in the "MSYS2 MINGW64" shell:

```bash
pacman -S --needed mingw-w64-x86_64-gcc mingw-w64-x86_64-cmake mingw-w64-x86_64-pkgconf mingw-w64-x86_64-shaderc mingw-w64-x86_64-glslang mingw-w64-x86_64-spirv-cross mingw-w64-x86_64-vulkan-headers
```

Drag your `.cue` onto `build-game.bat`, or run it and pick the file. When it
finishes, `play.bat` opens the launch panel and the game.

**Linux.** Install the compiler, CMake and graphics prerequisites from the
[build instructions](documentation/04-build-and-run.md), then:

```bash
./build-game.sh /path/to/your-disc.cue
./play.sh
```

**Android.** Add `--android` to either command to also build the APK. It
needs the Android SDK and NDK and a JDK 17 or newer. The disc image is not put
in the APK: the app asks for it on first launch.

The disc must be the USA release, SLUS-00583 (`.cue`/`.bin`, CloneCD
`.img`/`.ccd`/`.sub`, or a raw MODE2/2352 image). The first build takes a
while. The [manual](GAME_MANUAL.md) covers controls and options.

#### Optional: the optimized build

`build.py` makes the normal build, which is quick to rebuild. For the fastest
game, build it again with link-time and profile-guided optimization (LTO+PGO)
and install that executable. It is the one to use on older hardware: it is
how the game is played on an older laptop and on a low-power PC with integrated
graphics. It makes no compromise: the same game, features and settings, built
from the same source with the same math; only the speed changes. **The first
release will ship this build.**

```bash
.venv/bin/python recomp/tools/local/optimized_build.py pgo
.venv/bin/python recomp/tools/local/optimized_build.py install --from pgo
```

`pgo` builds an instrumented game, plays it through a training route by itself
and rebuilds from what it measured (about 75 minutes the first time; `use`
rebuilds from the last training in about 9). Play it with the same `run.py`,
which prints which build it launches. `optimized_build.py install --restore`
puts the normal build back. Details in the
[build notes](documentation/554-d23ah-lto-pgo-build.md).

### Windows

The Windows version is built on Linux, with
[llvm-mingw](https://github.com/mstorsjo/llvm-mingw) as the cross-compiler.
Building on Windows itself has not been tried. Building it needs Podman, CMake,
Wine for the test start, your disc in `game/`, and about 10 GB.

The first time, training builds play the game by themselves, so that the
compilers learn what runs most; allow about 2 hours. The
[release guide](documentation/705-d24-release-guide.md) has the steps. After
that, one command makes all four downloads, Windows and Linux, in about 20
minutes, and starts each one once:

```bash
.venv/bin/python recomp/tools/release/release.py
```

The Windows part alone is `recomp/tools/release/build_windows.py`.

## What is in here, and what is not

The port's own source is under [recomp/](recomp/): the title code, controls,
renderer work, patches, build tools and tests. The PSXRecomp framework and the
shared UI are pinned submodules; our framework changes live in one tracked
patch that the build applies. The build generates the game code from your disc
on your machine. No disc image, generated game code, save or extracted art is
distributed.

## Credits

- **[PSXRecomp](https://github.com/RetroPortingToolKit/psxrecomp)**, the
  PlayStation static recompiler this port is built on, by Matthew Stanley (mstan)
  and the RetroPortingToolkit team (PolyForm Noncommercial 1.0.0). Our framework
  changes are in `recomp/patches/time-to-kill-accepted-source.patch`. The components it
  credits, including PCSX-Redux's OpenBIOS (MIT) and libchdr (BSD-3-Clause), are
  listed in its
  [THIRD_PARTY_ATTRIBUTION.md](https://github.com/RetroPortingToolKit/psxrecomp/blob/main/THIRD_PARTY_ATTRIBUTION.md).
- **[Alexbeav's PS1 Recomps](https://github.com/alexbeavs-ps1-ports/psxrecomp-ports)**
  by Alexbeav: the PS1 recompilation ports and build kits
  this project follows. Our `recomp/psxrecomp` submodule is pinned from Alexbeav's
  PSXRecomp fork ([Alexbeav/psxrecomp](https://github.com/Alexbeav/psxrecomp)).
- **[recomp-ui](https://github.com/RetroPortingToolKit/recomp-ui)**, the shared
  launcher and in-game UI, by RetroPortingToolkit (MIT), pinned as `recomp/recomp-ui`.
- **[3x5 Microfont](https://github.com/nimaid/microfont)** by nimaid (CC0 1.0):
  the Modernized inventory switcher digits.
- **[Anton](https://github.com/googlefonts/AntonFont)** by the Anton Project
  Authors and **[Barlow Condensed](https://github.com/jpt/barlow)** by the Barlow
  Project Authors (SIL Open Font License 1.1): the letters of the setup window.
- **Original UI art** by MusicMonsterMod, including the inventory frame,
  crosshair, mission-item icons, medkit, steroids, invincibility,
  invisibility, Double Duke, the challenge-item icon and the used-item tick.
  [UI art inventory](recomp/assets/ui/README.md).
- **Custom Bio Mask first-person mesh** by MusicMonsterMod.
- **Piano interpolation of "Grabbag" by Lee Jackson**, performed by
  MusicMonsterMod by ear, for the playable saloon piano. A
  free, non-commercial fan work; the composer's notices:

  > Grabbag (Duke Nukem Theme) - composed by Lee Jackson
  > Copyright ©1995 Lee Jackson. All rights reserved.
  >
  > Duke Nukem is © 1999-2011 Gearbox Software, LLC. All rights reserved.
  > Duke Nukem, the Duke Nukem nuclear symbol, Duke Nukem Forever, Gearbox
  > Software and the Gearbox logo are registered trademarks of Gearbox
  > Software, LLC in the U.S. and/or other countries and used here under
  > license.
- **Belfry bell audio**: adapted from [Creepy Bell Fx](https://pixabay.com/sound-effects/film-special-effects-creepy-bell-fx-246592/)
  by **IdoBerg**, under the Pixabay Content License.
- **Bio Mask audio**: adapted from [Gas Decompression](https://pixabay.com/sound-effects/film-special-effects-gas-decompression-329819/)
  by **CreatorsHome**, under the Pixabay Content License.
- **Night-vision audio**: adapted from [Old camera flash](https://pixabay.com/sound-effects/technology-old-camera-flash-6800/)
  by **MichelleGrobler** (Freesound), distributed through **freesound_community**
  on Pixabay under the Pixabay Content License.
  [Audio notes](recomp/assets/audio/README.md).
- **README images**: captured from the original project's build, except the
  banner, captured from this one.
- **Game icon** (window, taskbar, launcher and executable): our own capture
  from this build, composited by MusicMonsterMod with the public-domain
  ["KaBoom"](https://commons.wikimedia.org/wiki/File:KaBoom_(8248032542).jpg)
  photo by the U.S. Marine Corps behind Duke.

Third-party licenses remain applicable: the title scaffold has its license in
`recomp/LICENSE`; framework and UI dependencies keep their own licenses. The
root MIT notice does not relicense those dependencies.

## Disclaimer

An unofficial fan project, not affiliated with or endorsed by Gearbox, 3D
Realms, n-Space, GT Interactive or Sony. Duke Nukem and Time to Kill are
trademarks of their owners. The screenshots show the game running in this
port; any image will be removed at a rights holder's request.
