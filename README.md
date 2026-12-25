# ICE CLIENT

Fabric client mod for Minecraft Java 1.21.11 (Java 21, Yarn mappings).

Use it only in singleplayer or on servers that allow these features. Most public servers ban them.

## Build
Push to GitHub; the `build` workflow uploads `iceclient-1.1.2.jar`.
Locally (JDK 21, Gradle 9.2.1): `gradle clean build`, output in `build/libs/`.

## Install (Zalith Launcher 2)
1. Create a Fabric 1.21.11 instance (Loader 0.18.4 or newer).
2. Put Fabric API and `iceclient-1.1.2.jar` in its `mods` folder.
3. Add an on-screen button mapped to **Right Shift** (rebindable in Controls).

## Controls
- Tap a module to toggle it. Long-press, right-click or tap `>` for settings.
- Keybind: tap the Keybind box, then press a key.
- Tap a number box to type a value (open the keyboard, press Enter).
- HUD Editor (next to X): ClickGUI color theme and Horizontal / Vertical layout.
- ESC or `X` closes.

## Modules
- Player: Auto Totem (re-checks on every inventory packet).
- Combat: Kill Aura (no aiming needed; Multi Target rotates one hit per cooldown; Players is off by default),
  Auto Crystal (Obsidian in slot 1, End Crystal in slot 2; backs off where the server refuses placement).
- Visual: Xray Ores and Xray Blocks (box and/or line, up to 32 chunks, only chunks the server has sent),
  Player ESP, Free Cam (move keys, jump/sneak for up/down, sprint for faster; always starts off).
  View bobbing and hurt tilt are off while any of these is on.
- Misc: Language (English by default, or Tiếng Việt), Coordinates, FPS, Keystrokes. Position, size, color and opacity are in each module's settings.

No anti-cheat bypass of any kind. A server may reject or punish hits and placements.

## Config
`config/iceclient.json`. 1.0.x configs are migrated and copied to `iceclient.json.v1.bak`.

## Icon
The icon appears where mod lists show mod icons. It does not change a launcher's instance icon.

## Verification status
1.1.2 has not been compiled or tested in game yet.
