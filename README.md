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
> use [1.14.0 or newer](https://github.com/snakeaxe/newwind-utils/releases), which removes all of these.
> The old downloads have been taken down.

A client-side Fabric mod for Newwind. Track cooldowns, look up gear and upgrade
costs, preview a loadout, and keep a record of dungeon runs.

**Minecraft 26.4 and 26.4.1** | **Java 25** | **Fabric Loader 0.20.0+** | **Fabric API for your version**

## Install

1. Open [Releases](https://github.com/snakeaxe/newwind-utils/releases) and download
   `newwindutils-1.14.0-mc26.4.jar` for Minecraft 26.4 and 26.4.1, or
   `newwindutils-1.14.0-mc26.3.jar` for Minecraft 26.3 (Fabric Loader 0.19.3+). To build
   it yourself, follow [Build](#build). The 26.3 source is on the `mc26.3` branch.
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
- **HUD colors**: every HUD has its own text color, text opacity, background
  color and background opacity on its settings page. Use the picker or type a
  hex code. Default restores the original color.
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
- **Wardrobe** saves up to ten gear sets, compares them and shares them as codes.
- **Auction reminders** let you set an alert from an auction listing. A tilde
  marks an approximate countdown.
- **Dungeon Stats** tracks loot, chests, kills, teams, run times and personal
  bests. Enable it under **M > Dungeon Stats** or `/dstats settings`. It starts
  off and can be limited to dungeons. See the [integration notice](src/client/resources/DUNGEON-STATS-NOTICE.txt).
- **Turkey-Chan** shows spawn alerts and waypoints from chat announcements.
- **Area radius** draws a circle on the ground for items with an area effect, such
  as Cupid's Scythe, Heliast, Blizzard Bag and the horns, even with particles off. Dashed
  circles are estimates. The mod measures some items as you play, or you can set a
  radius under **M > Area radius**.
- **Night alerts** follow the day/night cycle of each world you visit and keep
  counting after you leave. A popup, sound and on-screen timer tell you when
  night falls. Alerts start on for Newwind's seasonal worlds; switch any world on
  or off under **M > Night alerts**. A tilde marks an estimated time.

### Optional chat and commands

Under **M > Dailies**, **Auto /daily** and **Auto /vote auto** are independent
and off by default. `/vote auto` claims every vote at once every 24 hours; it
only works for players with the max rank, and does nothing otherwise. If the server gives no readable cooldown, the mod pauses
that command until you choose **Retry paused cooldowns**.

**Readable joins** shows a Tab match for hidden Obscura joins and leaves, only
when a single recent change to the Tab list matches the message.

The **Troll** tab is off by default:

- **Auto /like** and **Auto /dislike** run the command for each name on your
  lists, even if the player is offline. The mod reads the cooldown from the
  server's reply and waits until it ends. A name on both lists is only disliked.

## New in 1.14.0

- **Removed:** Auto Welcome Back, Auto GG and the message that named the player
  you hit, even if they were invisible. The mod no longer sends chat messages by
  itself or writes the names of players you hit to the log.
- **Added:** area radius circles, night alerts, and text and background colors for
  every HUD.
- **Changed:** Readable joins has its own tile in the mods menu.

## New in 1.8.0

The Lunar-style NWutils menu, HUD editor, wiki and cost planner replace the
older menus, in a green theme. Enemy bind timers now appear above nametags only,
not as screen cards. Hidden Obscura leaves are named like joins. The Troll tab
adds Auto /like and Auto /dislike. Held items are identified by
weighing their lore, name and server data together.

## Wardrobe and catalog in 1.7.5

Each tab is a saved set. Hover another tab to compare it with the open one.
Click a slot to choose gear, or right-click it to cycle upgrades. A yellow + marks
an upgraded item. Hover an effect box to see which items give it. **Share set**
copies a code; right-click the + tab to add a set from a copied code.
**Edit set** renames, copies, empties or deletes a set.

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
on macOS and Linux. Use `build/libs/newwindutils-1.14.0+mc26.4.jar` in Minecraft.
The separate `-sources.jar` is for developers.

The build runs regression checks for daily commands, auction timers, file
backups, dungeon data, item identity, Tab matching, the Troll tab and upgrade
costs. Check the menus and server-specific behavior in
Minecraft before relying on the displayed values.
