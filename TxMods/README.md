# txmods

Personal Fabric client mod for **Minecraft 26.2** (Java 25). A single mod that bundles every TxMods client tweak and ships as one JAR.

## Features

| Default key | Feature |
|---|---|
| `C` (hold) | Hold-to-zoom (FOV 25.5), smooth camera while held, hides hand, faster spyglass FOV ramp. |
| `B` (toggle) | Fullbright — skips the lightmap render so the world stays at full brightness. On by default. |
| `X` (hold) | Ore ESP. |
| `LCtrl` (hold) | Locks the shulker box / container tooltip preview on the current item. |
| — | Always-sprint (sprint key reads as held). |
| — | Armor HUD, custom status-effect list, and main-hand melee attack tooltip (total damage). |
| — | Player highlight. |
| — | Fast load: faster resource pack ZIP scanning, hides level loading / reload overlays, disables title screen fade, freezes during server reconfiguration. |
| — | Render optimizations: precise FPS cap, entity / block-entity renderer cache, empty particle pass skip. |
| — | FPS reducer: 1 FPS minimized, 5 FPS unfocused, 5 FPS when AFK > 30s. |
| — | Fullscreen auto-iconify so the window minimizes on Alt+Tab / focus loss. |
| — | Rotating top-right minimap with team-colored player heads. |
| — | Removes useless title/options screen buttons, CubeCraft auto-gg, ender pearl trajectory preview. |

All keybinds are rebindable in **Options → Controls** under the single **TxMods** category.

## Build

```
gradlew build
```

Produces the mod JAR at `build/libs/txmods-26.2-1.0.0.jar` and copies it to `dist/` (via the `collectJars` task).

To produce just the JAR without running checks:

```
gradlew collectJars
```

To wipe build outputs:

```
gradlew clean
```

## Install

Drop `dist/txmods-26.2-1.0.0.jar` into your Minecraft `mods/` folder.

Requires:

- Fabric Loader `>= 0.19.3`
- Fabric API `>= 0.153.0+26.2`
- Minecraft `26.2`
- Java `25`

## Layout

```
build.gradle                 # loom plugin, Java 25 toolchain, deps, collectJars task
settings.gradle              # plugin management + rootProject.name
gradle.properties            # MC / Loader / Loom / fabric-api versions
src/
├── client/
│   ├── java/com/teslicek/txmods/        # all features + a single mixin/ package
│   └── resources/txmods.client.mixins.json
└── main/resources/                       # fabric.mod.json + assets/txmods (icon, lang)
```
