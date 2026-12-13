# TxMovementFix

Client-side Fabric mod for **Minecraft 26.4** (Java 25) that brings back 26.2 behavior that 26.3 changed, on every server:

- Other players and mobs move exactly like they did in 26.2.
- Swings take their pose and length from the item in hand again, so switching items mid-swing (for example out of a spear lunge) no longer plays the old item's swing on the new one.

## Movement

### Problem

26.3 servers send entity movement as a path of per-tick positions, and the client replays it with `SteppedInterpolationHandler`. Servers that run an older version behind ViaVersion / ViaBackwards, or older servers joined through ViaFabric, only have one position per update. ViaVersion encodes each of those as a path with a single step that lasts 3 ticks. The stepped handler appends every one of them to its queue, the queue grows faster than it drains, and playback keeps speeding up and slowing down to catch up. Jumps and stairs look the worst.

### Fix

Every living entity in the client world uses `LinearInterpolationHandler`, the 26.2 interpolation Mojang kept in 26.3 and 26.4, instead of `SteppedInterpolationHandler`. Since 26.4, players pick their own stepped handler instead of the one shared by living entities; TxMovementFix replaces that one too, so other players move like in 26.2 again. Each update retargets the entity to the new position and it glides there from where it is over 3 ticks, the same as 26.2. Stepped paths from native 26.3 servers are treated the same way: only their end position is used. The integrated singleplayer server keeps its own movement tracker, so only rendering on your side changes. Boats, minecarts, display entities, experience orbs, shulkers and fishing hooks keep their own handlers.

## Swing pose and length

26.2 gave every item one swing animation and read it from the item in the swinging hand: each tick for the swing length (with Haste and Mining Fatigue), and each frame for the pose, from the item shown in first person (the old item while it lowers after a switch) and from the held item in third person. 26.3 stores the animation of the item you swung when the swing starts, splits it into an attack and an interact animation, and takes other players' swings from the server's packet, which ViaVersion always fills with the default swing for older servers. Switching items mid-swing then plays the old item's swing (for example the spear's stab and its longer timing) on the new item, and other players' spear stabs show as plain swings on those servers.

TxMovementFix brings the 26.2 rules back for every living entity on your side. Each swing uses the attack animation of the item in the swinging hand (the 26.2 swing animation; only spears change it), the swing is refreshed from the held item every tick, so its pose and length follow item switches while its progress is kept, and in first person the pose comes from the item being shown. The integrated singleplayer server keeps its own swings.

## Build

```
gradlew build
```

Produces `build/libs/txmovementfix-26.4-1.0.0.jar` and copies it to `dist/`.

## Install

Drop `dist/txmovementfix-26.4-1.0.0.jar` into your Minecraft `mods/` folder.

Requires:

- Fabric Loader `>= 0.19.5`
- Minecraft `26.4`
- Java `25`
