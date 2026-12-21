# Frickbear’s 3 DS

Play on the AYN Thor with the camera feed on the upper screen and a touchable floor plan below. Tap a camera to switch feeds, or lower the monitor to reach the doors, mask, flashlight and fan.

## Setup

1. Download the original Windows 2.2.4 ZIP from [Five Nights at Frickbear’s 3 + Four Layers Down on Game Jolt](https://gamejolt.com/games/frickbears3/930477). Leave it zipped.
2. Follow the [build and installation guide](BUILDING.md) to install the Android player and import the ZIP. The player uses [gmRunner](https://github.com/KliffDesaix/gmrunner) and SDL2. Game files are separate.
3. Open **Frickbear’s 3 DS** on the upper screen. The game includes flashing lights, sudden loud sounds and jumpscares.

## Controls

| Action | Lower screen | Controller mapping |
| --- | --- | --- |
| Continue from the warning or title prompt | Tap the lower screen | A (Space) |
| Confirm a menu choice | Tap the highlighted choice | A (Space) |
| Choose a menu item or night guard | Tap the item to highlight it | D-pad |
| Back or pause | Back or Pause | B |
| Raise or lower the monitor | Monitor | D-pad down |
| Switch cameras | Tap a numbered camera on the floor plan | Right stick and right trigger |
| Put on the mask | Mask | D-pad up |
| Use a door | L Door / R Door | D-pad left / right |
| Flashlight and fan | Light / Fan | L / R |
| Move the pointer | Slide across the grid | Right stick |
| Left / right click | Tap the grid or hold L Click / R Click | Right / left trigger |
| Move in a minigame | Use the controller | Left stick or D-pad |
| Open the player menu | Android Back | Start + Select |

The lower screen follows the current selection. Tap once to highlight a different choice, then tap the highlighted choice to confirm. The title menu shows Continue only when the game offers it. With the monitor open, tap a camera to switch immediately. The top screen keeps the camera feed and original floor plan.

**Android Back** opens the six-button player menu. Change filtering, adjust game volume, switch tap-to-click on or off, back up saves or leave the game. **B** opens the game's own pause menu during a night.

The controls above assume default keyboard bindings. If you rebind the game's keys, the touch buttons still send the defaults. On a single display the controller and upper touch input remain available. Windows mouse locking and Discord integration are unavailable. The 3D sections may need control adjustments.

### Saves and updates

The player uses `Android/data/dev.thor.frick3ds/files/Saves/FB3`. Choose **Saves** then **Back up** to copy saved .wario files into a ZIP under the same app's `files/Backups` folder. This captures progress already saved by the game. Copy the ZIP off the device before uninstalling or clearing app data. Updating with the same signing key keeps progress. The game folder and control settings are separate from WiiDS.
