# KXH Client 1.1.4

Fabric client mod for Minecraft Java 1.21.11 (Java 21, Yarn mappings).

Use it only in singleplayer or on servers that allow these features. Most public servers ban them.

## Build
Push to GitHub; the `build` workflow uploads `kxh-client-1.1.4-hotfix.jar`.
Locally (JDK 21, Gradle 9.2.1): `gradle clean build`, output in `build/libs/`.

## Install (Zalith Launcher 2)
1. Create a Fabric 1.21.11 instance (Loader 0.18.4 or newer).
2. Put Fabric API and `kxh-client-1.1.4-hotfix.jar` in its `mods` folder.
3. Add an on-screen button mapped to **Right Shift** (rebindable in Controls).

## Controls
- Tap a module to toggle it. Long-press, right-click or tap `>` for settings.
- Keybind: tap the Keybind box, then press a key.
- Tap a number box to type a value (open the keyboard, press Enter).
- HUD Editor (next to X): ClickGUI color theme and Horizontal / Vertical layout.
- ESC or `X` closes.

## Modules
- Player: Auto Totem, Auto Tool, Auto Eat, Inventory Manager.
- Combat: Aimbot (FOV circle), Kill Aura, Auto Weapon, Auto Crystal, Auto Click.
- Visual: Xray Ores, Xray Blocks (also covers block/chest finding and storage ESP), Player ESP,
  Entity ESP (hitboxes, tracers, item ESP), Nametags, Free Cam.
- Misc: Coordinates, FPS, Keystrokes, Language, Notifications, Friends, Profiles.

Body rotation is drawn locally only. No anti-cheat bypass of any kind.

## Config
`config/kxhclient.json`. Old `iceclient.json` settings are imported on first start (or from Misc > Profiles).

## Icon
The icon appears where mod lists show mod icons. It does not change a launcher's instance icon.

## Verification status
1.1.4 has not been compiled or tested in game yet.
