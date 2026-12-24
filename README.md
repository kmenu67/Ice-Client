# ICE CLIENT

Fabric client mod for Minecraft Java 1.21.11 (Java 21, Yarn mappings).

Use it only in singleplayer or on servers that allow these features. Most public servers ban them.

## Build
Push to GitHub; the `build` workflow uploads `iceclient-1.0.1.jar`.
Locally (JDK 21, Gradle 9.2.1): `gradle clean build`, output in `build/libs/`.

## Install (Zalith Launcher 2)
1. Create a Fabric 1.21.11 instance (Loader 0.18.4 or newer).
2. Put Fabric API and `iceclient-1.0.1.jar` in its `mods` folder.
3. Add an on-screen button mapped to **Right Shift** (rebindable in Controls).

## Controls
- Tap a module to toggle it. Long-press, right-click or tap `>` for settings.
- Tap a number box to type a value (open the keyboard, press Enter).
- HUD Editor: drag elements; pick one from the bottom tabs to edit it.
- ESC or `X` closes.

## Modules
Auto Totem, Kill Aura, Auto Crystal, Xray, Player ESP. Misc is empty on purpose.

- Xray draws outlines through walls on selected blocks (nearest first, capped by "Max outlines"), up to 32 chunks,
  including blocks remembered from chunks that have since unloaded. It cannot see chunks never received.
  It does not make terrain transparent and does not change chunk meshes or vanilla render distance.
- Kill Aura waits for the attack cooldown and can hit through walls (optional).
- Auto Crystal needs Obsidian in slot 1 and End Crystal in slot 2.
- Each module can be given a toggle key in its settings.
- No anti-cheat bypass of any kind.

## Config
`config/iceclient.json`. A corrupted file is renamed to `iceclient.json.corrupt` and defaults are restored.

## Verification status
1.0.1 has not been compiled or tested in game yet.
