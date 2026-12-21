# Newwind Utils

A client-side Fabric mod for Newwind. Track cooldowns, look up gear and upgrade
costs, preview a loadout, and keep a record of dungeon runs.

**Minecraft 26.3 to 26.4.1** | **Java 25** | **Fabric Loader 0.19.3+ (26.3) or 0.20.0+ (26.4.x)** | **Fabric API for your version**

## Install

1. Open [Releases](https://github.com/snakeaxe/newwind-utils/releases) and download
   the mod JAR for your version. Use the `mc26.4` JAR for 26.4 and 26.4.1, or the `mc26.3` JAR for 26.3. This branch builds the 26.4 JAR; the `mc26.3` branch builds the 26.3 one. To build, follow [Build](#build).
2. Close Minecraft. Replace the old Newwind Utils JAR in your instance's
   `mods` folder. Keep your `config` folder.
3. Start Minecraft and press **M**. Use **B** for item search and **U** for HUD
   settings. All three keys can be changed in Minecraft Controls.

If you already use standalone Dungeon Stats, remove its JAR to use the integrated
version. The mod reads your existing `config/dungeonstats` saves.

## Features

- **Target and self HUDs** show separate Bind, Gapple, Food and Elytra timers.
  Choose screen cards, nametags or both for targets. Preview the layout and
  customize effect visibility and reminders.
- **Item search** finds items by category or lore. Look up key drops, inspect
  the held item, or calculate upgrade materials and sharpening costs.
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
readable Obscura joins show a Tab match only when a single recent addition
matches the join.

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
on macOS and Linux. Use `build/libs/newwindutils-1.7.5.jar` in Minecraft.
The separate `-sources.jar` is for developers.

The build runs regression checks for daily commands, auction timers, file
backups and dungeon data. Check the menus and server-specific behavior in
Minecraft before relying on the displayed values.
