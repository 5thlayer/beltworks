![Beltworks](https://raw.githubusercontent.com/5thlayer/beltworks/main/publish/beltworks-cover.png)

> **Want spline belts?** Those are **Simple Conveyor Belts** by Rearth, the mod Beltworks started from: [GitHub](https://github.com/Rearth/SimpleBelts) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/simple-conveyor-belts). Beltworks is a different mod, with belts laid on the block grid.

Beltworks adds Factorio-style belts to Minecraft, laid block by block on the grid and built to work with any tech mod. 

## Why?

Because I want my belts to work just like Factorio and I found no other mods to do it as I want.

It runs on **NeoForge** for **Minecraft 26.1.2**. It is early work, so please report any issues you find on [GitHub](https://github.com/5thlayer/beltworks/issues).

To play Beltworks beside every other FactoryWorks mod, install the [FactoryWorks Showcase](https://www.curseforge.com/minecraft/modpacks/factoryworks-showcase) modpack from CurseForge.

## Features

- **Tiles merged into transport lines.** A belt is laid one tile per block, one belt item per tile, facing the way you look. Tiles feeding one another join into a transport line that moves as one, around corners and up and down slopes. A tile holds eight items, so a line is a buffer as well as a route, and when its end backs up you can see the items waiting.
- **One gesture lays a whole stretch.** Press `N` to switch the Stretch on; it is off until you do, and your game remembers it. Then sneak-click a tile item to start a stretch, sneak-click again to add an anchor, then click where it ends. The stretch is laid, and paid for, in one go, and goes round a block in its way. While you aim, the Placement Preview draws what the click would lay, in red where it would be refused. Press `N` again and a sneak-click places one tile, as in vanilla.
- **Slopes, and crossing over a line.** A line climbs or descends one block per block of travel. A tile climbs only where it is set to, so lines laid one over another never join by accident, whatever order you lay them in: bind the Climb key, then press it with a tile in hand to set the next one placed down, level or up, or aimed at a placed tile to set that one. A stretch changes height only where you press Raise (`G`) or Lower (`B`), so you cross a line by raising, adding an anchor past it, and lowering.
- **Tiers.** Transport belts, splitters, loaders and feeders come in four tiers. Belts, splitters and loaders carry 15, 30, 45 and 60 items a second, and feeders a tenth of that. Each piece caps only its own flow, so a line of mixed tiers runs at its slowest piece.
- **Splitters.** A splitter takes two belts in and sends two belts out, splitting evenly and sending everything to one side when the other backs up. Build balancers from them.
- **Works with any tech mod, through the loader.** A loader set against any inventory, vanilla or modded, pulls items from it onto the belt or pushes them into it. Right-click a loader with an item to filter what it moves; FTB Filters' smart filters work too.
- **Feeders, one belt for a row of machines.** A feeder moves items one at a time from what its head reaches to what its tail reaches: a chest, a machine, or any level tile along a line, which runs on past it. Its head also picks up items lying on the ground, and its tail never drops items loose: with nowhere to put them, it waits. Each arm reaches one, two or three blocks, over whatever stands between; press Head Reach (`H`) or Tail Reach (`J`) on a held feeder or while aiming at a placed one, and the tail can turn left or right. Feeders come in the four tiers, moving 1.5, 3, 4.5 and 6 items a second, and take a filter the way a loader does.
- **Dismantle.** Sneak-click a line's tile with a wrench or a pickaxe, then click another tile of the same line: everything between them comes up with its items.

## Gallery

Beltworks carries a gallery of its features: one working scene each but Dismantle, a filtered splitter, loader and feeder, feeders working a row of furnaces, and two furnaces fed from a belt of coal and a belt of raw iron, with a sign naming it, built in a row east of where you stand, its lines already carrying items. It is a datapack in the jar, **Beltworks Gallery**, off until you turn it on in a world's Data Packs screen or with `/datapack enable "mod/beltworks:gallery_pack"`. Then `/function beltworks:gallery/build` builds every scene, and `/function beltworks:gallery/<scene>` one of them, such as `splitters`. Click a scene's sign to build it again from the start, once its chests have run dry. A function needs cheats in single player (on at world creation, or Open to LAN with cheats) or operator rights on a server. The gallery clears the ground it builds on and changes nothing else; it adds no recipes, loot or worldgen.

## Dependencies

NeoForge and Groundworks, the library that plans and previews placements. Install Groundworks alongside Beltworks.

## Credits

Beltworks builds on two works, both under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/):

- **Simple Conveyor Belts** by Rearth ([GitHub](https://github.com/Rearth/SimpleBelts) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/simple-conveyor-belts)), whose code and textures Beltworks modifies.
- **unused-textures** by malcolmriley ([GitHub](https://github.com/malcolmriley/unused-textures)), which the belt and feeder textures come from.

Code is MIT and assets are CC BY 4.0. See [NOTICE](https://github.com/5thlayer/beltworks/blob/main/NOTICE) for the full credits and [LICENSE](https://github.com/5thlayer/beltworks/blob/main/LICENSE) for how each file is licensed; the jar carries both. Source is on [GitHub](https://github.com/5thlayer/beltworks).
