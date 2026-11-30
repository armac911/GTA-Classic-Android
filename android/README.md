# GTA Classic Android Port 0.7.1

0.7.1 adds automatic directional driving (default), retains manual F/R and classic driving, and adds a launcher icon. Automatic direction chooses forward or reverse according to vehicle orientation, with hysteresis near sideways input. 0.7 introduced the in-game settings gear, touch editor, haptics, gamepad auto-hide, save backups, diagnostics and cheats. Experimental quick checkpoints require compatible gameplay settings (select manual F/R to try a previous 0.7 modern checkpoint).

0.4 adds true expanded gameplay viewports (4:3, 16:9 or fit to device), correct 4:3 menu/cutscene presentation, and left/right F/R positioning (right by default). Wide viewports retain the original vertical field of view and pixel proportions; HUD and sprite coverage follow the wider world. Touch controls respect device display cutouts.

0.3.2 expands the Controls launcher page with a guide to original and modern movement and driving, forward/reverse, touchscreen actions and default physical controller mappings. Gameplay is unchanged.

0.3.1 adds forward/reverse selection for Modern driving, with an in-vehicle-only F/R button and remappable R3 default. Modern walking and driving are the fresh settings defaults; explicit existing preferences are preserved. Right-hand touchscreen actions use custom icons and rounded translucent buttons.

0.3 offers experimental 60 FPS display interpolation with the original 70 Hz audio/engine timer and 23.3 Hz gameplay simulation, independently selectable vehicle controls, and a selectable virtual joystick. Smooth mode uses the additional display-only renderer even at 1x; the menu stays at its original rate.

0.2.1 adds an optional FPS overlay under Graphics (enabled by default). It counts successful native surface buffer posts over elapsed real time and shows the actual render dimensions, rather than counting 70 Hz engine ticks.

0.2 adds an AndroGaming launcher, configurable modern/classic on-foot movement, physical controller remapping, original/2x/3x rendering and linked credits. Existing data and saves remain compatible.

0.1.2 fixes the touch D-pad layout by explicitly positioning all four buttons in a fixed-size cross.

0.1.1 fixes importing the self-extracting Rockstar installer EXE on Android by streaming the embedded ZIP from its first local file header.

Experimental native ARM64 Android backend for OpenGTA (GPL-3.0), built from upstream commit `77c97f60bc2fa8723f164e9aab0b7ed19632d819`. This is an unofficial project, not affiliated with Rockstar Games. No original game data is included.

Install the APK on Android 8.0 or later (ARM64), launch it and select your original `GTAINSTALLER.exe` or `GTAINSTALLER.zip` from Rockstar's 2002 re-release. The installer is not executed; two data cabinets are copied into private application storage. Allow roughly 700 MB free for temporary import and persistent data.

Touch controls: arrows, CAR/OK (Enter), FIRE (Ctrl), JUMP (Space), HORN (Tab), WEAPON (X), BACK (Esc). Physical controllers: D-pad or left stick, A (Enter), Y (Ctrl), B (Space), X (next weapon), R1 (previous weapon), L1 (horn), Start (Esc). Original 4:3 rendering, basic native audio and local saves. First experimental build; Android device testing is still needed.

## Build

Use JDK 17 or later, the Android SDK platform 35 jar, SDK build tools and NDK r28c. Export `ANDROID_BUILD_TOOLS`, `ANDROID_PLATFORM_JAR` and `ANDROID_NDK` pointing at the corresponding installations. Run `bash android/build.sh`. The APK is generated in `android/build/`. Keep your signing key for upgrades.

Desktop smoke test (no game data is included in this source):

```sh
gcc -O1 -std=gnu11 -DOG_ANDROID -Isrc -Iandroid $(find src -name '*.c' ! -name platform_gasm.c) android/smoke.c -lm -o /tmp/gta-android-smoke
/tmp/gta-android-smoke /path/to/extracted/installer mission 1 512 0
/tmp/gta-android-smoke /path/to/extracted/installer mission 1 512 1
gcc -O1 -std=gnu11 -DOG_ANDROID -Isrc -Iandroid $(find src -name '*.c' ! -name platform_gasm.c) android/vehicle_smoke.c -lm -o /tmp/gta-vehicle-smoke
/tmp/gta-vehicle-smoke /path/to/extracted/installer 256
/tmp/gta-vehicle-smoke /path/to/extracted/installer -256
```
