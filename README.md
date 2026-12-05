# Librarian Trade Finder Plus
A Fabric mod that rerolls a librarian villager until it offers the enchanted book you want.

This is a fork of [Librarian Trade Finder](https://github.com/Greeenman999/LibrarianTradeFinder) by **Greenman999**, who wrote the original mod and its search loop. Licensed under GPL-3.0 like the original. If you only need the basics, use the original: [Modrinth](https://modrinth.com/mod/librarian-trade-finder).

## What's different
- **Config screen**: enchantment search, selected enchantments listed first, a level button and a price slider per enchantment. The slider can't go below the cheapest price that level can have.
- **Single lectern (budget mode)**: picks the broken lectern back up, walking to it if it lands out of reach, so one lectern is enough.
- **Stand spot**: the search uses the block in front of the lectern as your standing spot, walks you onto it at the start and back onto it after a pickup.
- **Search markers**: the lectern spot, the stand spot and the villager being rerolled are outlined in the world. Each one can be turned off.
- **Lecterns go to the offhand**: lecterns anywhere in your inventory are moved into the offhand automatically.
- **Axe switching**: starts with your best axe and switches to the next one from your hotbar or inventory when it breaks, or before it breaks if "Prevent axe breaking" is on.
- **Slow mode** is a slider (0 to 40 ticks per step).
- **Skipped books** and their prices can be printed in chat while searching.
- **Villager overlay** (off by default, F7): job, level and trade state above villagers, and which villager took which job block.
- `/tradefinder` (or `/tf`) with no arguments opens the config, and the pause menu has a Trade Finder button.

## Demo

https://user-images.githubusercontent.com/81023792/215837935-cf4967b6-59c7-4fef-88cf-0eba47f0b69f.mp4

## Installation
Download the jar from [Modrinth](https://modrinth.com/mod/librarian-trade-finder-plus) or the GitHub releases, and remove the original Librarian Trade Finder if you have it (they can't be installed together).

### If you are playing on a server using an old minecraft version consider using [ViaFabric](https://modrinth.com/mod/viafabric) to use the latest client version.

Or clone the repository and run `./gradlew build`.
The compiled jar should be under build/libs/.

## Usage

1. Encase the villager in a 1x1 area.
2. Place down a Lectern in front of the villager.
3. (Optional) Set Keybindings (Open Config Screen [Default: `C`], Start/Stop Search [Default: `O`], Select Lectern [Default: `I`])
4. Look at the Lectern and either press keybinding to Select (Default: `I`) or execute `/tradefinder select`.
5. Carry at least one lectern (it is moved to your offhand automatically) and one or more axes. The faster the axe can break the lectern, the faster the search. With "Pick up lectern" on, one lectern is enough.
6. Open Config Screen with the keybinding (Default: `C`) or execute `/tradefinder config`.
7. On the left side, select the enchantments you want to search for, by simply clicking on them. Then enter the maximum price and level you want to search for.
8. Configure the other settings on the right to your liking.
9. Either press the Button `Start Search`, exit the config screen and press the keybinding to start the search (Default: `O`) or execute `/tradefinder start`.
10. If you want to stop the search before you found the enchantment, execute `/tradefinder stop` or press the keybinding (Default: `O`).


<details>
<summary><u>Usage Demo Video</u></summary>
https://youtu.be/yM-0zCL1qAw
</details>

### 1.19.4 and below
<details>
<summary>click to view</summary>
### Common Steps
1. Encase the villager in a 1x1 area.
2. Place down a Lectern in front of the villager.
3. Look at the Lectern and execute `/tradefinder select`.
4. Put enough lecterns in your off-hand and an axe in your main-hand. The faster the axe can break the lectern, the faster the mod will be able to search.

#### Continuation Single Search
5. Execute `/tradefinder searchSingle <enchantment> <maxPrice>` to start searching for you preferred enchantment. As soon as the mod found it, it will stop the search and message you.
6. If you want to stop the search before you found the enchantment, execute `/tradefinder stop`.

#### Continuation List Search
5. Execute `/tradefinder config` or open the config gui using modmenu.
6. Switch to 'List Enchantments' Tab. Then select all the enchantments you want to search for.
7. Execute `/tradefinder searchList` to start searching for the list. As soon as the mod found any enchantment you selected, it will stop the search and message you.
8. If you want to stop the search before you found a enchantment, execute `/tradefinder stop`.
</details>

## Common Issues

 - The error: "You are not looking at a lectern."
   - Make sure you are looking at the lectern and not the villager.
 - The lectern doesn't get broken.
   - Some anti-cheats can prevent breaking the lectern or interacting with the villager if you are not looking at it.
 - My Lecterns are disappearing.
   - Sometimes the lecterns dropped, can get behind the lectern or somewhere else. Stop the mod, break the lectern, and try to find all the items. Then start the search again.

### Problems with this fork go to [its issue tracker](https://github.com/safder2000/LibrarianTradeFinderPlus/issues), not to the original author.
