---
name: tester-app
description: Build, install and check Territoire Libre on the Android emulator or a USB phone, including simulated GPS positions, airplane mode, screenshots and logs. Use to confirm a change works, reproduce a bug, or take README screenshots.
---

# Test the app

If the tools are missing, step 1 of `PLAN.md` is not done: run `outils/installer-env.sh`, or create it as the plan describes.

## Run

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
outils/emulateur.sh
adb devices
./gradlew installDebug
adb shell am start -n ca.territoirelibre.app/.ActivitePrincipale
```

The debug app downloads its maps from this Mac. In another terminal, run `outils/servir-paquets.py` (`--debit 2` slows it down to test interruptions), then:

```sh
adb reverse tcp:8765 tcp:8765
```

The packs must exist in `donnees/paquets`: see `construire-paquets`.

With several devices connected, add `-s <serial>` to each `adb` command.

**USB phone:** the user opens Settings, About phone, taps "Build number" seven times, then enables USB debugging in Developer options and accepts the prompt on the phone.

## Simulate a position

Emulator only. **Longitude comes first.**

```sh
adb emu geo fix -73.0 45.5     # Montérégie, private land
adb emu geo fix -73.9 47.6     # Mauricie, public land
adb emu geo fix -74.0 57.0     # Nunavik, public land
adb emu geo fix -79.4 43.7     # Toronto, outside Québec
adb emu geo fix -74.01337 47.23572     # Zec Gros-Brochet, public land
adb emu geo fix -72.74291 47.62506     # Zec de la Croche, private land
adb emu geo fix -72.723048 47.62506    # 1.5 m from a boundary: "Limite à proximité"
```

STF returned the public or private value above for the first three points in December 2026.

## Offline, display and logs

```sh
adb shell cmd connectivity airplane-mode enable     # then disable
adb shell cmd uimode night yes                      # then no
adb shell settings put system font_scale 2.0        # then 1.0
adb exec-out screencap -p > capture.png
adb logcat --pid=$(adb shell pidof -s ca.territoirelibre.app)
```

Airplane mode does not cut `adb reverse`: to test a missing network in the debug app, also stop `outils/servir-paquets.py`. `adb shell svc wifi disable` puts the emulator on mobile data.

To test the update check, serve a copy of `donnees/paquets` whose `manifest.json` gives one pack another `version` and `fichier`. The automatic check runs once a week: use "Vérifier maintenant" in the settings.

Restore every setting afterwards. On a phone, ask before changing settings or clearing data: `adb shell pm clear` and uninstalling **erase the user's waypoints**.

Look at each screenshot before claiming that a screen works.

## Minimum check

Fresh start, map in airplane mode, both map types, overlay with one type hidden, status banner closed and open, position following and its stop on a drag, a coordinate search, a search by name (lake, zec, town), a tap on a lake and on a river, one waypoint created and still there after a restart, no error in the logs.
