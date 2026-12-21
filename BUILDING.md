# Local setup

For installation on the Thor, follow the [in-app setup guide](README.md#set-up-on-the-thor).

To build the player, use PowerShell 7, Python 3.11+, Git and JDK 21 on Windows. Run the commands from the directory containing the checkout. The scripts expect Android SDK 34 with Build Tools 34.0.0 and NDK 27.2.12479018 in `.tools/android-sdk` alongside `Frickbears3DS`. Put CMake and Ninja in `.tools/host-tools/cmake/data/bin`. Dependencies and native build outputs go in `build/frickbears3` beside the checkout.

```powershell
git clone https://github.com/Maddex712/Frickbears3DS.git
./Frickbears3DS/native.ps1
python Frickbears3DS/build.py --sdk .tools/android-sdk
```

The native build pins [gmRunner](https://github.com/KliffDesaix/gmrunner/tree/4094404046e5824584c8ba171024bc9d268697d8) and [SDL2](https://github.com/libsdl-org/SDL/tree/5d249570393f7a37e037abf22cd6012a4cc56a71). The patch connects room changes to the lower panel, keeps files local to this app, synchronizes the mouse cursor, handles lowercase external texture filenames, implements audio type queries and accepts decimal text as the left operand of subtraction. Keep gmRunner’s GPL and third-party licenses with the player. The APK includes the license texts under assets/licenses.

The output is `Frickbears3DS/out/Frickbears3DS-debug.apk`. The optional `install.py` script supports ADB deployment. The desktop ZIP stays separate from the build. Do not publish the game files, saves or logs.

## Import checks

From the checkout, run the following with JDK 21 and a local copy of the original game ZIP. The test uses a temporary directory.

```powershell
javac -encoding UTF-8 -d out/import-test app/GameImport.java tests/ImportCheck.java
java -Xmx64m -cp out/import-test org.gmrunner.app.ImportCheck "$HOME/Downloads/frickbears3-4ld-v2.2.4.zip"
```

`tests/PickerTest.java` exercises the Android activity with Robolectric 4.14.1 and JUnit 4.13.2 on API 34. Supply the built APK as the Android resource APK and set the JVM property `fb3.zip` to the original ZIP path to include the full handoff to the game activity.

## PC checks

The patched Linux runner can use SDL offscreen and a throwaway save directory. Build the `gmrunner` target separately from the Android target, after `native.ps1` stages the files from `native/`. Run each route from a new empty capture folder. Set `RUNNER` to the absolute executable path and `GAME` to the unpacked game folder. Use a disposable copy of a Night 1 save for the first route and an empty directory for the fresh route.

```bash
export SDL_VIDEODRIVER=offscreen THOR_TEST=1 THOR_WIDTH=412 THOR_SWEEP=1
export THOR_SHOTS=420,585,730,840,1010,1130,1200,1320,1630,1775
"$RUNNER" "$GAME" --save-dir "$NIGHT_COPY" --hidden --gles --fast --mute --frames 1800 \
  --screenshot "$THOR_SHOTS" --screenshot-dir . \
  --press '60:SPACE,460:SPACE,680:S,745:SPACE,870:SPACE,1070:S,1150:AT:120;187,1155:LMB,1250:S,1360:W,1460:W,1540:ESCAPE,1690:ESCAPE'
python3 "$PROJECT/tests/verify_layouts.py" .

cd "$FRESH_CAPTURE"
export THOR_SHOTS=410,570,770,920,1040,1120
"$RUNNER" "$GAME" --save-dir "$EMPTY_SAVE" --hidden --gles --fast --mute --frames 1140 \
  --screenshot "$THOR_SHOTS" --screenshot-dir . \
  --press '60:SPACE,460:SPACE,660:SPACE,820:S,960:ESCAPE,1060:S'
python3 "$PROJECT/tests/verify_layouts.py" . --fresh
```

`PROJECT` is the absolute path to Frickbears3DS. The layout check reads the native lower-panel frames and touch rectangles. Android still owns display attachment, touch delivery, the six-button player menu and the blackout layer. Check these on hardware with the title open, while switching cameras and when returning from pause.
