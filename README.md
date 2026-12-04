# TxClient

Fabric client mods for **Minecraft 26.3** (Java 25). Each mod lives in its own folder with its own Gradle build and ships as its own JAR, so you can install any combination. None of them need Fabric API.

## Mods

| Mod | JAR | What it does |
|---|---|---|
| [TxMods](TxMods) | `txmods-26.3-1.0.0.jar` | Every TxMods client tweak in one mod: zoom, fullbright, ore ESP, player outlines, armor and effect HUD, melee tooltip, container previews, minimap, freecam, voice chat on Simple Voice Chat servers, a screenshot folder link, movable server packs and more. Every tweak has its own switch in the TxMods settings menu. |
| [TxOptimizations](TxOptimizations) | `txoptimizations-<version>+mc26.3.jar` | Removes repeated per-frame work from the render thread without changing settings or what you see. Always renders on Vulkan, and does not support Sodium, Iris or the mods whose work it replaces. |
| [TxMovementFix](TxMovementFix) | `txmovementfix-26.3-1.0.0.jar` | Brings back 26.2 behavior that 26.3 changed: 26.2 movement smoothing for players and mobs, splash potion break sounds on servers older than 26.3, and first-person swing poses that follow the item in hand. |
| [TxVersionSpoof](TxVersionSpoof) | `txversionspoof-26.3-1.0.0.jar` | Joins servers as a 1.21.11 client by translating the 1.21.11 protocol to 26.3 inside the connection. |

Each folder's README describes its mod in detail.

## TxVersionSpoof

The **Spoof 1.21.11** button in the top left corner of the Multiplayer screen turns it on and off. The choice is saved in `config/txversionspoof.properties`, and it starts off. While it is on, the client joins as 1.21.11 (protocol 774) and TxVersionSpoof rewrites the connection between the 1.21.11 and 26.3 formats: registries and tags, chunks, block states and light, entities and their data, items and their components, and text components. A server resource pack made only for 1.21.11 still loads without its core shaders, which 26.3 cannot compile.

## Install

Download the JARs you want from [Releases](https://github.com/Teslicek/TxClient/releases) and drop them into your Minecraft `mods/` folder.

Requires:

- Fabric Loader `>= 0.19.5`
- Minecraft `26.3`
- Java `25`

## Build

Every folder is a separate Gradle project that needs JDK 25:

```
cd TxOptimizations
gradlew build
```

The JAR lands in that folder's `build/libs/` and is copied to its `dist/`.

## History

Each folder keeps the full commit history of the repository it came from: [Teslicek/txmods](https://github.com/Teslicek/txmods), [Teslicek/TxOptimizations](https://github.com/Teslicek/TxOptimizations) and [Teslicek/TxMovementFix](https://github.com/Teslicek/TxMovementFix). TxVersionSpoof is published here for the first time.
