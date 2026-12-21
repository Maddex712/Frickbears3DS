<h1 align="center">Frickbear’s 3 DS</h1>

<p align="center">
  <strong><a href="https://github.com/Maddex712/Frickbears3DS/releases/download/v0.3-test/Frickbears3DS-debug.apk">Download APK · 0.3-test</a></strong>
  &nbsp; · &nbsp; <a href="https://gamejolt.com/games/frickbears3/930477">Get the game</a>
  &nbsp; · &nbsp; <a href="https://github.com/Maddex712/Frickbears3DS/releases/tag/v0.3-test">Release notes</a>
</p>

Watch the camera feed on the AYN Thor’s upper screen. Tap any of eight cameras on the lower floor plan to switch views, or lower the monitor to reach the doors, mask, flashlight and fan.

<p align="center">
  <a href="docs/screenshots/title.png"><img src="docs/screenshots/title.png" width="47%" alt="The restaurant on the top screen and Continue selected on the lower menu"></a>
  <a href="docs/screenshots/cameras.png"><img src="docs/screenshots/cameras.png" width="47%" alt="Dining Area feed above the floor plan with CAM 2 highlighted below"></a>
  <br>
  <sub>Title menu and Night 1 camera feed · Paired PC captures · Tap either image for full size</sub>
</p>

<p align="center">
  <a href="#set-up-on-the-thor">Setup</a> · <a href="#controls">Controls</a> · <a href="#saves-and-updates">Saves and updates</a> · <a href="#troubleshooting">Troubleshooting</a>
</p>

## Set up on the Thor

You can install everything on the handheld. The APK contains the Android player. Download the game separately from Game Jolt.

| Requirement | Details |
| --- | --- |
| Device | AYN Thor · ARM64 · Android 11 or newer |
| Game | Five Nights at Frickbear’s 3 + Four Layers Down · Windows 2.2.4 ZIP |
| Storage | About 1 GB free after downloading the ZIP |

1. **Install the [APK](https://github.com/Maddex712/Frickbears3DS/releases/download/v0.3-test/Frickbears3DS-debug.apk)** and open Frickbear’s 3 DS on the upper screen.
2. Tap **Open Game Jolt** and download the [original Windows ZIP](https://gamejolt.com/games/frickbears3/930477). Leave it zipped.
3. Return to the app, tap **Import game ZIP** and choose the file from **Downloads**. The game starts when the import finishes.

<p align="center">
  <a href="docs/screenshots/import.png"><img src="docs/screenshots/import.png" width="540" alt="First launch with the Import game ZIP and Open Game Jolt buttons"></a>
  <br>
  <sub>First launch · Android simulation</sub>
</p>

**Preview status** — This version still needs hands-on testing on the Thor. The game includes flashing lights, sudden loud sounds and jumpscares.

## Controls

On the title and guard menus, tap a choice to highlight it, then tap the highlighted choice to confirm. On the camera map, one tap switches feeds immediately.

| Action | Touchscreen | Controller |
| --- | --- | --- |
| Continue from the warning or title prompt | Tap the lower screen | A |
| Highlight a menu item or guard | Tap the item | D-pad |
| Confirm | Tap the highlighted item | A |
| Back or pause the night | Back or Pause | B |
| Raise or lower the monitor | Monitor | D-pad down |
| Switch cameras | Tap a numbered camera | Right stick + right trigger |
| Put on the mask | Mask | D-pad up |
| Use a door | L Door / R Door | D-pad left / right |
| Flashlight / fan | Light / Fan | L / R |
| Aim the pointer | Slide on the grid | Right stick |
| Left click / right click | Tap the grid or hold L Click / R Click | Right / left trigger |
| Move in a minigame | Use the controller | Left stick or D-pad |
| Open player settings | Android Back | Start + Select |

**B** opens the game’s pause menu during a night. **Android Back** opens the player menu for filtering, volume, tap-to-click, save backups and leaving the game.

<details>
<summary><strong>See guard selection and the in-game pause menu</strong></summary>

<p align="center">
  <a href="docs/screenshots/guard.png"><img src="docs/screenshots/guard.png" width="47%" alt="Mike highlighted below his portrait and Normal difficulty"></a>
  <a href="docs/screenshots/pause.png"><img src="docs/screenshots/pause.png" width="47%" alt="Paused office above the lower menu with Resume selected"></a>
  <br>
  <sub>Paired PC captures</sub>
</p>
</details>

## Saves and updates

**Updating from 0.2-test?** Install the new APK over the existing one. If the game is already installed, it opens directly with your saves and settings.

To make a backup, press **Android Back**, open **Saves** and choose **Back up**. This copies the progress the game has already saved. Copy the resulting ZIP off the device before uninstalling or clearing app data.

| Files | Location in internal storage |
| --- | --- |
| Game saves | `Android/data/dev.thor.frick3ds/files/Saves/FB3` |
| Backup ZIPs | `Android/data/dev.thor.frick3ds/files/Backups` |

## Troubleshooting

- **ZIP rejected?** Choose the original 2.2.4 Windows download from Game Jolt. The importer checks the exact file. GitHub source archives, save backups and repacked ZIPs won't work.
- **Import stopped?** Check that the download finished and that you still have 1 GB free. Pick the ZIP again to retry.
- **Only one screen active?** Open the app on the upper screen with both displays enabled. On one display, you can still use the controller and upper touchscreen.
- **Controls feel wrong?** The touch buttons use the game’s default keyboard bindings. Restore those bindings if you changed them. Windows mouse locking is unavailable, so 3D sections may need controller adjustments.

[Report a problem](https://github.com/Maddex712/Frickbears3DS/issues/new?template=player-problem.yml) with the app version and what happened on each screen. Keep game files, saves and personal details out of public reports.

## Credits and source

This unofficial Android player runs the [original game from Game Jolt](https://gamejolt.com/games/frickbears3/930477) using [gmRunner](https://github.com/KliffDesaix/gmrunner) and [SDL2](https://github.com/libsdl-org/SDL). The APK includes the runtime and third-party license texts.

[Build from source](BUILDING.md) · [Browse releases](https://github.com/Maddex712/Frickbears3DS/releases)
