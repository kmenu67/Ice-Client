# ICE CLIENT 1.1.3 Hotfix

Fabric client mod for Minecraft Java 1.21.11 (Java 21, Yarn mappings).

Use it only in singleplayer or on servers that allow these features. Most public servers ban them.

## Build
Push to GitHub; the `build` workflow uploads `iceclient-1.1.3-hotfix.jar`.
Locally (JDK 21, Gradle 9.2.1): `gradle clean build`, output in `build/libs/`.

## Install (Zalith Launcher 2)
1. Create a Fabric 1.21.11 instance (Loader 0.18.4 or newer).
2. Put Fabric API and `iceclient-1.1.3-hotfix.jar` in its `mods` folder.
3. Add an on-screen button mapped to **Right Shift** (rebindable in Controls).

## Controls
- Tap a module to toggle it. Long-press, right-click or tap `>` for settings.
- Keybind: tap the Keybind box, then press a key.
- Tap a number box to type a value (open the keyboard, press Enter).
- HUD Editor (next to X): ClickGUI color theme and Horizontal / Vertical layout.
- ESC or `X` closes.

## Modules
- Player: Auto Totem.
- Combat: Aimbot (turns the real camera; FOV, range and speed; uses Kill Aura's target filters),
  Kill Aura (range limited to your vanilla reach; checks that each hit did damage),
  Auto Crystal (finds End Crystal and Obsidian anywhere in the hotbar).
- Visual: Xray Ores and Xray Blocks (box and/or line, updated as blocks change), Player ESP, Free Cam.
- Misc: Language, Coordinates, FPS, Keystrokes.

No anti-cheat bypass of any kind.

## Config
`config/iceclient.json`. 1.1.3 starts with fresh settings; an older file is kept as `iceclient.json.old`.

## Icon
The icon appears where mod lists show mod icons. It does not change a launcher's instance icon.

## Verification status
1.1.3 has not been compiled or tested in game yet.
