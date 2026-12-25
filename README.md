# Newwind Utils

> [!CAUTION]
> **Do not use version 1.8.0 or any earlier version on Newwind.** They contain
> blacklisted features and cannot be used on the server:
>
> - **Showing invisible players' names** when you hit them (every version up to 1.8.0)
> - **Auto Welcome Back** (1.7.5 to 1.8.0)
> - **Auto GG** (1.8.0)
>
> Features that send public chat messages without you typing them are not allowed.
>
> Turning the features off is not enough. Remove the JAR from your `mods` folder and
> wait for a newer release. All of these are removed in the next version.
> The old downloads have been taken down, so there is nothing to install until then.

A client-side Fabric mod for Newwind. Track cooldowns, look up gear and upgrade
costs, preview a loadout, and keep a record of dungeon runs.

**Minecraft 26.3 to 26.4.1** | **Java 25** | **Fabric Loader 0.19.3+ (26.3) or 0.20.0+ (26.4.x)** | **Fabric API for your version**

## Install

1. Open [Releases](https://github.com/snakeaxe/newwind-utils/releases) and download
   the mod JAR for your version. Use the `mc26.4` JAR for 26.4 and 26.4.1, or the `mc26.3` JAR for 26.3. This branch builds the 26.4 JAR; the `mc26.3` branch builds the 26.3 one. To build, follow [Build](#build).
2. Close Minecraft. Replace the old Newwind Utils JAR in your instance's
   `mods` folder. Keep your `config` folder.
3. Start Minecraft and press **M** for the NWutils mods menu. Use **B** for the
   wiki and **U** for the HUD editor. All three keys can be changed in Minecraft
   Controls.

If you already use standalone Dungeon Stats, remove its JAR to use the integrated
version. The mod reads your existing `config/dungeonstats` saves.

## Features

- **NWutils mods menu** (M) has one tile per feature. Turn features on and off,
  star favorites, and open simple settings pages. Filter by HUD, PvP, Newwind,
  Tools or Troll.
- **HUD editor** (U) shows every enabled HUD with sample data. Drag to move,
  scroll to resize, right-click for settings and press R to reset. The NWutils
  button in the middle fades out while you drag.
- **Nametag timers and self HUD** show separate Bind, Gapple, Food and Elytra
  timers. Enemy timers appear above nametags. The self HUD has bar and classic
  styles.
- **Wiki** (B) lists items by category with a search for names, effects and
  upgrades. Click an item to see its stats, effects and upgrades beside the list.
  Items are drawn as real items, so they use your resource pack.
- **Cost planner** shows what it takes to max an item. Sharpness, Unbreaking and
  the upgrade each get a row with a start and a target, and the grand total adds
  up every ticked row. Start from your held item, the base item or your own
  numbers. Rune tiers add up each tier in between.
- **Wardrobe** previews equipment, health, defense and on-hit effects.
- **Auction reminders** let you set an alert from an auction listing. A tilde
  marks an approximate countdown.
- **Dungeon Stats** tracks loot, chests, kills, teams, run times and personal
  bests. Enable it under **M > Dungeon Stats** or `/dstats settings`. It starts
  off and can be limited to dungeons. See the [integration notice](src/client/resources/DUNGEON-STATS-NOTICE.txt).
- **Turkey-Chan** shows spawn alerts and waypoints from chat announcements.

### Optional chat and commands

Under **M > Dailies**, **Auto /daily** and **Auto /vote auto** are independent
and off by default. `/vote auto` claims every vote at once every 24 hours; it
only works for players with the max rank, and does nothing otherwise. If the server gives no readable cooldown, the mod pauses
that command until you choose **Retry paused cooldowns**.

**Auto Welcome Back** sends a customizable public greeting. Set the delay,
cooldown and player lists in the menu. The blacklist takes priority. Optional
readable Obscura joins and leaves show a Tab match only when a single recent
change to the Tab list matches the message.

The **Troll** tab is off by default:

- **Auto /like** and **Auto /dislike** run the command for each name on your
  lists, even if the player is offline. The mod reads the cooldown from the
  server's reply and waits until it ends. A name on both lists is only disliked.
- **Auto GG** sends a win message after you kill a player and a lose message
  after a player kills you. It reads death messages in the form "victim ... by
  killer ...".

## New in 1.8.0

The Lunar-style NWutils menu, HUD editor, wiki and cost planner replace the
older menus, in a green theme. Enemy bind timers now appear above nametags only,
not as screen cards. Hidden Obscura leaves are named like joins. The Troll tab
adds Auto /like, Auto /dislike and Auto GG. Held items are identified by
weighing their lore, name and server data together.

## Wardrobe and catalog in 1.7.5

Click a slot to choose gear. Right-click to cycle upgrades. Hover to read the
selected upgrade or use the arrow below the hands to open the equipment list.
All four armor slots are on the left. Both hands are on the right, with shields
first in the offhand picker. Health wraps every ten hearts.

The [wiki snapshot](https://wiki.newwindserver.com/gods) from December 15, 2026
includes 504 items, 439 upgrade recipes including rune tiers, and 424 key drops.
Twenty item IDs were corrected, including Lichus, Anniversary Helmet and
Crystalline Shards. Paragon's health upgrade uses the player-confirmed one
heart while held. Mysafir's alternate forms use iron gear for preview unless
a matching stack is available.

Catalog entries link to their sources. Item previews and estimated effects can
differ from server behavior. See the [quick start](QUICK-START.txt) for a sample loadout.

## Updating from earlier versions

The 1.7.5 project includes integrated Dungeon Stats, a redesigned wardrobe and
the refreshed item catalog. Radius guides, cloud outlines, day/night countdown,
chat filters and editable prices have been removed. Resetting settings keeps
custom items, auction reminders and daily cooldowns. If the mod cannot read
a settings or stats file, check its directory for a recovery copy ending in `.bak`.

## Build

With JDK 25 selected, run `.\gradlew.bat build` on Windows or `./gradlew build`
on macOS and Linux. Use `build/libs/newwindutils-1.8.0+mc26.4.jar` (or the
`mc26.3` JAR from that branch) in Minecraft.
The separate `-sources.jar` is for developers.

The build runs regression checks for daily commands, auction timers, file
backups, dungeon data, item identity, Tab matching, the Troll tab and upgrade
costs. Check the menus and server-specific behavior in
Minecraft before relying on the displayed values.
