# TxMovementFix

Client-side Fabric mod for **Minecraft 26.3** (Java 25) that brings back 26.2 behavior that 26.3 changed, on every server:

- Other players and mobs move exactly like they did in 26.2.
- Splash and lingering potions play their break sound again on servers older than 26.3.
- Switching items in the middle of a swing (for example a spear lunge) no longer spins the new item in your hand.

## Movement

### Problem

26.3 servers send entity movement as a path of per-tick positions, and the client replays it with `SteppedInterpolationHandler`. Servers that run an older version behind ViaVersion / ViaBackwards, or older servers joined through ViaFabric, only have one position per update. ViaVersion encodes each of those as a path with a single step that lasts 3 ticks. The stepped handler appends every one of them to its queue, the queue grows faster than it drains, and playback keeps speeding up and slowing down to catch up. Jumps and stairs look the worst.

### Fix

Every living entity in the client world uses `LinearInterpolationHandler`, the 26.2 interpolation Mojang kept in 26.3, instead of `SteppedInterpolationHandler`. Each update retargets the entity to the new position and it glides there from where it is over 3 ticks, the same as 26.2. Stepped paths from native 26.3 servers are treated the same way: only their end position is used. The integrated singleplayer server keeps its own movement tracker, so only rendering on your side changes. Boats, minecarts, display entities, experience orbs, shulkers and fishing hooks keep their own handlers.

## Splash potion sound

In 26.2, level events 2002 (splash potion) and 2007 (instant potion) played both the particles and the break sound. 26.3 moved the sound to the new level events 1053 and 1054, so servers older than 26.3 only trigger the particles, and ViaVersion does not add the missing events. TxMovementFix plays the break sound on 2002 and 2007 again, exactly like 26.2, and ignores 1053 and 1054 so native 26.3 servers do not play it twice.

## First-person swing pose

26.2 took the swing pose and the swing length from the item currently in your hand. 26.3 stores both from the item you swung when the swing starts, so switching items mid-swing plays the old item's swing (for example the spear's stab and its longer timing) on the new item. TxMovementFix remembers whether your last swing was an attack or a use, and every tick refreshes your own swing from the item you are holding now (its pose and its length with Haste and Mining Fatigue), like 26.2. Progress is kept, as in 26.2. Only your own player is affected.

## Knockback recorder

Every hit you land on a player or mob is reported in chat one second later and appended to `txmovementfix-knockback.csv` in the game folder. For each hit it records:

- Expected: sprint knockback when the server thinks you are sprinting and your swing was over 90% charged (vanilla's rule), otherwise normal knockback, with the reason. The server's sprint state is followed from every sprint start and stop your client sends, and is switched off after each sprint hit, because the server stops your sprint there without telling your client; holding sprint does not start it again until your client sends a new sprint start (a sprint reset). The log also shows how many ticks before the hit your last sprint start was sent.
- The target's movement for jump resets: whether it was standing on the ground when you hit, and how high it went afterwards.
- Every packet your client sent from 3 ticks before the hit to 1 tick after it, in order, with its tick relative to the hit: the attack, the swing (`punch`), sprint starts and stops, the keys held (`player_input`), positions and tick ends.
- Whether the server registered the hit (its damage packet for the target), and whether the target was still invulnerable from damage less than 10 ticks earlier.
- How the target really moved, from the positions the server sent: its speed away from you before the hit, its knockback speed worked back from how far it flew over 6 ticks with vanilla's air drag, and the farthest it got from where it stood within one second.
- The knockback velocity, when the server sends it to you: the push your hit added along the hit direction (vanilla keeps half of the target's previous velocity, so that half is taken out). Normal knockback adds 0.40, a sprint hit about 0.70. Many servers only send it to the player who was hit; there, sprint versus normal is not judged.

Red lines are hits the server ignored, registered hits after which the target moved less than 0.5 blocks away and never faster than 0.2 blocks per tick, and sprint hits for which the server sent only normal knockback.

## Build
## Build

```
gradlew build
```

Produces `build/libs/txmovementfix-26.3-1.0.0.jar` and copies it to `dist/`.

## Install

Drop `dist/txmovementfix-26.3-1.0.0.jar` into your Minecraft `mods/` folder.

Requires:

- Fabric Loader `>= 0.19.5`
- Minecraft `26.3`
- Java `25`
