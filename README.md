<img width="1672" height="941" alt="1997 GTA Classic on Android" src="https://github.com/user-attachments/assets/49b44cc5-2169-452a-b9b8-68ea486ff5ff" />


# GTA Classic Android

An unofficial native ARM64 Android port of the original **Grand Theft Auto (1997)**, developed by [AndroGaming.com](https://androgaming.com/) using [OpenGTA](https://github.com/emdzej/opengta).

**Current version: 0.7.1 (pre-release, pre-1.0).** The project runs the C engine directly on Android; it does not use DOSBox or a Windows emulator. No original game data is distributed.

### A note on controls

GTA was originally designed in 1997, and its controls are understandably dated by today's standards. We've done our best to make walking and driving feel more natural on modern touchscreens and gamepads while preserving the original game's physics. There is still room for improvement, especially when driving. If you have suggestions, please open an [issue](https://github.com/armac911/GTA-Classic-Android/issues) or, if you'd like to contribute a fix, submit a [pull request](https://github.com/armac911/GTA-Classic-Android/pulls). Feedback and contributions are very welcome.

## Gameplay Video


https://github.com/user-attachments/assets/1cbf546a-278b-406d-81ae-1884e6f36edd





## Features

- Import the Rockstar Classics Windows installer (EXE or ZIP).
- Original 4:3, expanded 16:9 and fit-to-device gameplay viewports; 1×, 2× and 3× rendering.
- Original 23.3 FPS presentation or experimental 60 FPS interpolation, retaining the original 70 Hz timer and gameplay timing; optional FPS display.
- Independent classic or modern walking and three selectable driving modes.
- Customizable touch D-pad or joystick, action button placement, sizes and opacity; optional haptics.
- Remappable physical controllers and automatic touch-control hiding.
- In-game settings gear, optional cheats, original progress backup/restore, experimental quick checkpoints and local diagnostics.

## Installation

1. Use an ARM64 device running Android 8.0 or later.
2. Install the APK from [Releases](../../releases); allow installation from your chosen source if prompted.
3. Obtain your own copy of Rockstar's 2002 Windows re-release (`GTAINSTALLER.exe` or `GTAINSTALLER.zip`). Allow roughly 700 MB of free space for import.
4. Open the launcher, select **Import game EXE or ZIP**, choose the installer, then **Play**.

The Windows installer is never executed. The app extracts its data cabinets into private application storage. Updates signed with the same key can be installed over earlier versions; back up saves before an update.

## Controls

| Mode | Description |
| --- | --- |
| Modern walking (default) | Move in the selected screen-relative direction. |
| Classic walking | Original rotation and forward movement. |
| Directional driving — automatic (default) | Point ahead to drive forward or behind the car to reverse. |
| Directional driving — manual F/R | Point and drive; choose forward/reverse with F/R or R3. |
| Classic driving | Original acceleration, reverse and steering. |

Use **Controls** in the launcher to change modes, choose touch movement and remap controller buttons. Tap the in-game gear to edit touch controls, access quick checkpoints or cheats, or return to the launcher.

## Testing and limitations

Tested on the Samsung Galaxy S24 FE during development. Version 0.4 was reported to maintain 60 FPS across graphics modes on that device; performance varies by device. Automated native tests initialized 17 mission sections and verified checkpoint reconstruction across all six single-player chapters. Version 0.7.1's automatic direction-selection tests passed for all 1,024 headings. Full mission playthroughs, broader controller/device testing and quick-load reliability remain ongoing. Multiplayer and London expansions are not supported targets.

Quick checkpoints replay input from the mission start and verify the reconstructed state. They are not instant memory snapshots and require compatible settings. Keep ordinary progress backups separately. Prior modern driving checkpoints may require manual F/R mode.

## Build

On Linux install JDK 17, Android SDK platform 35, SDK build tools and Android NDK r28c. Set these variables to your own installations:

```sh
export ANDROID_BUILD_TOOLS=/path/to/sdk/build-tools/35.0.0
export ANDROID_PLATFORM_JAR=/path/to/sdk/platforms/android-35/android.jar
export ANDROID_NDK=/path/to/sdk/ndk/28.2.13676358
bash android/build.sh
```

Output: `android/build/GTA-Classic-Android-0.7.1.apk`. The script generates a local debug signing key if none exists; private release keys are never distributed. A locally signed APK may not be able to upgrade the distributed APK.

The pure direction test needs no original data:

```sh
cc -Wall -Wextra android/direction_test.c -o /tmp/gta-direction-test
/tmp/gta-direction-test
```

See [Android development notes and changelog](android/README.md) for additional native tests, and [upstream documentation](https://opengta.emdzej.pl/) for the engine.

## Credits

- [AndroGaming.com](https://androgaming.com/) — Android launcher, native backend, importer, controls and mobile adaptation.
- [OpenGTA](https://github.com/emdzej/opengta), emdzej and contributors — underlying portable engine (upstream baseline `77c97f60bc2fa8723f164e9aab0b7ed19632d819`).
- [OpenGTA upstream credits](https://opengta.emdzej.pl/credits) — CityScape documentation, Smacker research, Scale2x / xBR, OpenRF and OpenBallance.
- [Carnage3D](https://github.com/codenamecpp/carnage3d) — prior art referenced by OpenGTA.
- [gasm](https://github.com/emdzej/gasm) — upstream runtime and preservation work.
- [Android SDK / NDK](https://developer.android.com/ndk) — Android toolchain and runtime APIs.

## License

The source is licensed under the [GNU GPL v3](LICENSE). Grand Theft Auto is © 1997 DMA Design / Rockstar Games. This unofficial port is not affiliated with or endorsed by Rockstar Games. Users must supply their own original game data.
