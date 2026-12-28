# txmods

Personal Fabric client mod for **Minecraft 26.4.1 and 26.4** (Java 25). A single mod that bundles every TxMods client tweak and ships as one JAR.

## Features

| Default key | Feature |
|---|---|
| `C` (hold) | Zoom: hold to zoom (FOV 25.5), smooth camera while held, hides hand. |
| `B` (toggle) | Fullbright — skips the lightmap render so the world stays at full brightness, and skips the per-entity light lookup that only feeds the lightmap. On by default. |
| `X` (hold) | Ore ESP: when you press the key, the area 4 chunks around you and 32 blocks above and below is scanned once, and while you hold it every ore cluster is outlined through walls, one color per ore: diamond, emerald, gold, iron, copper, redstone, lapis, coal, ancient debris and nether quartz. Storage blocks of the same materials (raw and refined, netherite with ancient debris) are outlined too. |
| `LCtrl` (hold) | Container preview: shulker boxes, and chests and barrels that carry their contents, show those contents as an item grid in the tooltip instead of vanilla's text list. Holding `LCtrl` in an inventory locks the tooltip in place, so you can move the mouse over the grid and see the tooltip of each item inside. |
| — | Always sprint (sprint key reads as held). |
| — | Anti darkness (blindness/darkness fog and darkness scale cleared). |
| — | No fog — removes the normal outdoor distance fog, the fog at the edge of the render distance and rain fog, like turning fog off in Sodium's settings. Water, lava, powder snow and the boss fight world fog stay as in vanilla, and so does the sky and cloud fade at the horizon. On by default. |
| — | Armor HUD: your armor pieces shown next to the hotbar. |
| — | Effect list: a TxMods status effect list replaces vanilla's effect icons. |
| — | Melee tooltip: weapon tooltips show the total main-hand melee damage. |
| Vanilla **Highlight Players** (unbound) | Outline key: the vanilla spectator key that makes players glow also works outside spectator mode, for every other player. |
| — | Invisible players: a red box around every invisible player who is not a spectator. |
| — | Target outline: a red box around the player under your crosshair when your main-hand item can hit them (not while your hands are busy, not with piercing weapons, and not beyond a weapon's own attack range). While you spectate a player in first person, their crosshair is shown and the player under it is outlined. |
| — | Free cursor — the mouse is never confined to the fullscreen window, so in menus it can move to other monitors. |
| — | Fullscreen focus — exclusive fullscreen stays up when you click another monitor or window, as on Minecraft 26.3, instead of minimizing the game. |
| `M` (toggle) | Rotating top-right minimap with team-colored player heads. On by default. |
| `O` (toggle) | Block outlines — darkens each `block/` sprite's rim a bit so the edge matches that block's color. On by default; toggling reloads resources. |
| — | TNT timer — primed TNT shows remaining fuse as `2.4s` / `2.3s` above it (green / yellow / red). On by default. |
| — | Pearl preview: while you hold an ender pearl in either hand, a green ring marks where it would land. |
| `F4` (toggle) | Freecam: the camera leaves your body and flies with the movement keys (jump up, sneak down, sprint for double speed) while your player stands still with the hand hidden. The camera can fly into blocks and see through them: since 26.4, vanilla checks the blocks at the camera instead of at your eyes to draw the block texture over the screen, so freecam skips that check. Attacking, using items, the inventory, dropping, swapping hands, pick block and hotbar slot changes are blocked, and taking damage ends freecam at once. |
| — | Offhand clicker: while you hold use with a full block in your offhand, use repeats at a random rate between the **Min CPS** and **Max CPS** sliders (4 to 50 per second) instead of vanilla's fixed repeat. It pauses in menus, in freecam, in spectator mode and while you are using an item. |
| — | Clean menus: removes the copyright line (which opens the credits) from the title screen, and the **Telemetry Data** and **Credits & Attribution** buttons from Options. It also hides the packs that installed mods add for their own textures and text (TxMods registers one itself when Fabric API is not installed) from the resource pack list. They stay loaded, because they are required packs that the game always keeps under your own packs. |
| — | Classic pause: the pause menu without vanilla's row of icon buttons. That row becomes the **Mods** button (or **Give Feedback** and **Report Bugs** without the Mod list tweak), **Options** shares its row with **Player Reporting**, and a server's own pause menu button sits next to **Mods**. |
| — | Classic menus: brings back three menu behaviors that 26.4 changed. Hovering an entry in a list you select from (servers, worlds, languages and the others) no longer draws the grey outline 26.4 also uses for the selected entry, so only the entry you clicked is outlined, as in 26.3. Item tooltips keep each line on one row instead of wrapping long names and lore at 170 GUI pixels. In the creative inventory, the tab names and the Destroy Item tooltip show next to the cursor again instead of below or above the tab. On by default. |
| — | CubeCraft auto gg: says `gg` in chat when a CubeCraft game ends (the chat line offering Play Again, Map Selection and Leave), at most once every 5 seconds. |
| `Q` (double tap) | Double tap drop: `Q` only drops the held item when you press it twice on the same hotbar slot within 350 ms. `Ctrl+Q` still drops the whole stack at once. |
| — | Server list tabs — the multiplayer screen gets `Your Servers` and `All Servers` tabs plus a search box. `All Servers` starts with 3,817 public servers in alphabetical order, collected once from serverlist.cc, the Lunar Client server mappings, Minehut and the server pages of minecraftservers.org, minecraft-mp.com, minecraft-server-list.com, topg.org and other list sites. Every one answered a status ping when the list was built (DNS SRV records included) and accepts 1.21 or newer clients (status protocol 767 or higher); duplicates were merged by domain, by name, by the same domain name on another TLD with the same icon or MOTD, and by an identical icon and MOTD. The tab is a normal, fully editable server list saved to its own `servers_public.dat`, so editing, deleting, adding and reordering work there and never touch your own `servers.dat`; while a search is active, reordering is off because the visible positions are not the list positions. The list loads in the background when the game starts and saves at most once a second and when the screen closes; a save only copies each entry's fields on the render thread, and the icon encoding and file write run on a background thread. In both tabs every row you can see is pinged the moment it is shown, each on its own virtual thread, and the rest of the list is pinged in the background 24 at a time in list order (a background ping keeps its slot until the server answers or fails, at most 5 seconds, and leaving the screen stops the background pass), so opening the list costs no CPU burst while every server still gets pinged. DNS SRV lookups use a separate DNS context per lookup, because vanilla's single shared context let only one lookup run at a time (about 40 per second). While a server is pinging, vanilla draws its animated pinging bars into the row's cached status icon, and only the row that started the ping is told to refresh that icon when the answer arrives. The tabs, the search box and the list setup rebuild the rows, so a row built while its server was still pinging kept the frozen blue bars next to the MOTD that had already arrived; a row that drew the pinging animation now refreshes its own status icon as soon as the server is no longer pinging. |
| — | Account switcher — extra icon in the title screen icon row that lists the accounts stored by TxLauncher or Prism Launcher and swaps the running session to the one you pick. |
| — | Mod list — a **Mods** button next to Realms on the title screen and in the classic pause menu opens the list of installed mods, laid out like Mod Menu. |
| — | Ping equalizer: holds your ping on servers at the **Ping Target** set in the TxMods settings by delaying traffic in both directions. Off (0) by default. |
| — | Block server fonts — ignores TrueType fonts delivered by a server resource pack, the path a public exploit uses to reach the game's font reader for crashes and code execution. Bitmap and emoji fonts from servers are unaffected. On by default. |
| `Space` (hold) | No jump delay: while jump is held, vanilla only jumps again 10 ticks after the last jump, so under a low ceiling you land and stand still for a moment, while tapping jump skips that wait. With this on, holding jump taps it for you: after each jump the key counts as released until you touch the ground and as pressed on the tick you land, so you jump again at once and the server sees the same key presses as fast tapping. The press always falls on a ground tick, so an elytra never opens from it. Creative and spectator (where a double tap toggles flying), riding, ladders and water keep plain holding. On by default. |
| `V`, `Caps Lock` (hold) | Voice chat: talks to servers running the Simple Voice Chat plugin (2.6 protocol) without the mod. Hold `Caps Lock` to talk or switch to talking when you speak; `V` opens the voice chat settings with microphone, speaker, volumes, threshold, mute and deafen. Its **Players** list shows the voice chat players the minimap tracks, each with a volume slider (0 to 200%) and a mute button that are remembered per player. Players are heard from where they stand, and a mic icon after their name tag shows who has voice chat and who is talking, muted by you or has it switched off. A small icon in the bottom left shows your own state: talking, muted, deafened or not connected. Connecting gives up after 10 unanswered attempts, and **Retry** in the settings tries again. Windows only, and off while the Simple Voice Chat mod itself is installed. Opus audio comes from Concentus (BSD, see `LICENSE_concentus` in the JAR). On by default. |
| — | Screenshot folder link: the chat message after a screenshot gets **Show in folder** after the file name. Clicking the file name still opens the image as in vanilla, and clicking **Show in folder** opens the screenshots folder with that screenshot selected in Explorer or Finder; on Linux it opens the folder. The link only acts on files that are still in the screenshots folder, and like vanilla's own chat buttons it is never sent to the server. On by default. |
| — | Movable server packs: resource packs from a server (or a world's own pack) can be moved down below your packs or turned off in the resource pack list, like any of your own packs. Vanilla pins them to the top and does not let you turn them off. The choice is remembered for each pack in `txmods.json` under `serverPacks`, as how many packs sit above it, and is applied every time that server sends the pack again. The server is still told the pack loaded, so it does not kick you. Packs you turn on while a server pack is loaded go above it, like any newly turned on pack. Server packs are never written to the vanilla pack list in `options.txt`. On by default. |
| — (unbound) | CubeCraft anti-AFK — on any server, while a title or subtitle mentions "AFK", twitches you once a second (one tick forward, one tick back, sneaking, with a 3° yaw wobble) until the title clears. On by default. |

All keybinds are rebindable in **Options → Controls** under the single **TxMods** category.

## Settings menu

Every tweak has its own switch in the TxMods settings menu, opened with the **TxMods settings** key (unbound by default; set it under **Options → Controls → TxMods**). The menu is one screen: the offhand place clicker with its minimum and maximum CPS sliders comes first, then the hand size slider, which scales both first-person hands and the items they hold from 100% (vanilla) down to 0% (hidden) around the spot where the held item sits, next to the ping target field (see below), and the other tweaks follow as checkboxes in a grid of up to four columns, the CubeCraft ones (auto gg and anti-AFK) last; hovering a checkbox explains what the tweak does. A tweak that is switched off does nothing at all: its key is ignored and its hooks behave like vanilla. That includes the separate switches for the invisible player and crosshair target outlines and the spectator outline key, which share the debug renderer with ore ESP, the pearl preview and the TNT hologram. Every click and slider change is saved and applied immediately: switching block outlines reloads resources and switching off freecam leaves it. The fullbright (`B`), minimap (`M`), block outline (`O`) and anti-AFK keys still turn their tweak on and off while its switch is on. The server list ping fixes (concurrent pings, SRV lookups and the skipped status flushes) are always on, also for your own servers, and so are the wider field of view slider in **Options**, which goes from 30 up to 150 instead of 110, and the **Max Framerate** slider in **Video Settings**, which goes up to 1000 fps in steps of 10 before **Unlimited** instead of stopping at 250. Without TxMods the game stores Unlimited as 260, so a game that was set to Unlimited before installing TxMods starts at a 260 fps limit, and a value above 260 saved with TxMods is reset to vanilla's default of 120 when the game runs without it.

The switches are stored in `txmods.json` under `tweaks`; a tweak that is not listed there is on.

## Ping equalizer

The **Ping Target (ms)** field in the TxMods settings (digits only, 0 to 999, saved as `pingTarget` in `txmods.json`) holds your ping on servers at that value; every keystroke applies at once. With a target of 45 ms and a real ping of 22 ms, everything you send and everything the server sends waits 11.5 ms more, so the server and the F3 ping chart see 45 ms. Four times a second the client sends the ping request that vanilla's F3 network chart uses, subtracts the delay it added from the answer, and takes the median of the last 15 results as your real ping. The added delay follows route changes within a few seconds, and single spikes do not move it. Jitter on the real connection stays, and the equalizer can only add delay, so a target below your real ping adds nothing. An empty field or 0 means off: no delay is added and no extra packets are sent.

The delay sits next to the socket, below encryption and compression, so packets keep their order and protocol switches work as usual. When the server closes the connection, the close waits behind the delayed data, so a kick message sent right before it is still shown. Singleplayer is never delayed. If a server never answers ping requests, the game log says so once and no delay is added.

## Block server fonts

Since 1.20.5 the game draws TrueType fonts through FreeType, and a crafted font can corrupt that reader while a glyph is drawn. A server can push a resource pack, make the client download it with `require-resource-pack`, then send a title or chat line in one of its fonts, so the font reader runs on bytes the server chose. A public proof of concept, `minecraft2shell`, uses this to run a program on the player's machine on an unmodified client.

With **Block server fonts** on (the default, switched in the TxMods settings), a TrueType font is refused the moment its bytes would come from a downloaded server pack, before the font reader sees them. The font id then falls back to the normal font, as it would for any missing font. Only TrueType providers from server packs are refused; bitmap and emoji fonts from servers, and every font from your own packs, the game and other mods, load as before.

## Account switcher

The switcher reads the launcher's `accounts.json` — TxLauncher's or Prism Launcher's, telling them apart by their fields. It never writes to it and never asks for credentials. Both launchers refresh every stored Microsoft session when they start (TxLauncher also whenever it launches a game), and those sessions are valid for 24 hours, so accounts stay usable as long as you launched the game through the launcher that day. Accounts whose session has run out are listed as expired; restart the launcher to refresh them.

The switcher finds `accounts.json` from the running instance folder (walks up from the game directory), then TxLauncher's `LAUNCHER_HOME`, then the OS default data dirs (`TxLauncher`, then `PrismLauncher`). Override only if you did not launch through either:

```json
{
  "accountSwitcher": {
    "launcherDirectory": ""
  }
}
```

Switching is only possible from the title screen, and it replaces the session, profile, user API service and chat-signing keys. It also moves the friends and presence services to the new account: the game opens a signaling connection, the friends service, the friend list updater and the social manager once for the account it starts with, so the switcher marks the old account offline, closes its signaling connection and friend list updater, and starts new ones for the switched account the way the game does at startup. Without that, the client stayed connected as the starting account, another client on that account kept replacing its connection, and Mojang answered with HTTP 429.

## Mod list

The **Mods** screen is a port of Mod Menu's (MIT, see `LICENSE_modmenu` in the JAR), so it looks and behaves the same without Mod Menu or Fabric API installed: the searchable list with icons, summaries and badges on the left, and the selected mod's icon, name, version, authors, Website and Issues buttons, description, links, license and credits on the right. Mods nested in another mod's JAR sit under their parent, which expands when you click its icon. The filter button next to the search box shows the sort order (A-Z, Z-A, Has Update) and library visibility switches, which are saved in `txmods.json` under `modList`. Minecraft is the one entry with a config screen: its gear button, a click on its icon or a double click on its row opens the Options screen. Dropping mod JARs on the screen copies them into the mods folder, and **Open Mods Folder** opens it. On the title screen the Realms button shrinks to make room for **Mods**, the Realms notification icons are hidden, and the version text in the corner shows the number of loaded mods. In the pause menu the button takes the feedback row, or half of it when the server adds its own pause menu button. Both buttons are part of the **Mod list** tweak; the pause menu button needs the classic pause menu.

## Build

```
gradlew build
```

Produces the mod JAR at `build/libs/txmods-26.4.1-1.0.0.jar` and copies it to `dist/` (via the `collectJars` task).

To produce just the JAR without running checks:

```
gradlew collectJars
```

To wipe build outputs:

```
gradlew clean
```

## Install

Drop `dist/txmods-26.3-1.0.0.jar` into your Minecraft `mods/` folder.

Requires:

- Fabric Loader `>= 0.19.5`
- Minecraft `26.4.1` or `26.4`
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
