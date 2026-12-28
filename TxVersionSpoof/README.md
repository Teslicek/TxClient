# TxVersionSpoof

Client-side Fabric mod for **Minecraft 26.4.1 and 26.4** (Java 25). Two buttons in the top left corner of the Multiplayer screen switch its two parts on and off, and both choices are saved in `config/txversionspoof.properties`.

## Spoof 1.21.11

This one starts off. While it is on, the client joins as 1.21.11 (protocol 774) and TxVersionSpoof rewrites the connection between the 1.21.11 and 26.4 formats: registries and tags, chunks, block states and light, entities and their data, items and their components, and text components. A server resource pack made only for 1.21.11 still loads without its core shaders, which 26.4 cannot compile.

## 26.2 Movement

This one starts on. It brings back 26.2 behavior that 26.3 changed, on every server: other players and mobs move like they did in 26.2, and swings take their pose and length from the item in hand again, so switching items mid-swing (for example out of a spear lunge) no longer plays the old item's swing on the new one. It used to be the separate TxMovementFix mod. Remove `txmovementfix` from your `mods/` folder, since Fabric refuses to start with both.

### Movement smoothing

26.3 servers send entity movement as a path of per-tick positions, and the client replays it with `SteppedInterpolationHandler`. Servers that run an older version behind ViaVersion / ViaBackwards, or older servers joined through ViaFabric, only have one position per update. ViaVersion encodes each of those as a path with a single step that lasts 3 ticks. The stepped handler appends every one of them to its queue, the queue grows faster than it drains, and playback keeps speeding up and slowing down to catch up. Jumps and stairs look the worst.

Every living entity in the client world uses `LinearInterpolationHandler`, the 26.2 interpolation Mojang kept in 26.3 and 26.4, instead of `SteppedInterpolationHandler`. Since 26.4, players pick their own stepped handler instead of the one shared by living entities, and that one is replaced too. Each update retargets the entity to the new position and it glides there from where it is over 3 ticks, the same as 26.2. Stepped paths from native 26.3 servers are treated the same way: only their end position is used. The integrated singleplayer server keeps its own movement tracker, so only rendering on your side changes. Boats, minecarts, display entities, experience orbs, shulkers and fishing hooks keep their own handlers. An entity keeps the handler it got when it was created, so the switch applies from the next server you join.

### Swing pose and length

26.2 gave every item one swing animation and read it from the item in the swinging hand: each tick for the swing length (with Haste and Mining Fatigue), and each frame for the pose, from the item shown in first person (the old item while it lowers after a switch) and from the held item in third person. 26.3 stores the animation of the item you swung when the swing starts, splits it into an attack and an interact animation, and takes other players' swings from the server's packet, which ViaVersion always fills with the default swing for older servers. Switching items mid-swing then plays the old item's swing (for example the spear's stab and its longer timing) on the new item, and other players' spear stabs show as plain swings on those servers.

The 26.2 rules apply again to every living entity on your side. Each swing uses the attack animation of the item in the swinging hand (the 26.2 swing animation; only spears change it), the swing is refreshed from the held item every tick, so its pose and length follow item switches while its progress is kept, and in first person the pose comes from the item being shown. The integrated singleplayer server keeps its own swings.

## Build

```
gradlew build
```

Produces `build/libs/txversionspoof-26.4.1-1.0.0.jar` and copies it to `dist/`.

## Install

Drop `dist/txversionspoof-26.4.1-1.0.0.jar` into your Minecraft `mods/` folder.

Requires:

- Fabric Loader `>= 0.19.5`
- Minecraft `26.4.1` or `26.4`
- Java `25`
