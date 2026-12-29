# Star Stones

A Minecraft Fabric mod for fast travel between places: every Starstone gets a unique address of four glyphs. Enter an address at any other Starstone to travel to the stone it belongs to, or bind a scroll to the stone to travel to it from wherever you are.

The mod is inspired by [Waystones](https://modrinth.com/mod/waystones), but it is written from scratch and shares no code or assets with it. Another inspiration is the Stargate TV series: hence the name, and the Starstone's screen, where you dial an address glyph by glyph.

Note that this mod is intentionally simpler and more vanilla-friendly than Waystones: it doesn't include any world generation and keeps the number of added items and blocks to a minimum.

## Features

- **Starstone**: a two-block-tall obelisk showing its address, one glyph on each side
- **Travel screen**: right-click a Starstone and enter the address of another one; works across dimensions
- **Blank Scroll** and **Star Scroll**: carry the address of a Starstone with you and travel there from anywhere
- **Addresses are the key**: there is no list of stones to pick from, you travel where you know the address

## How to Use

### Travelling from a Starstone

1. Place a **Starstone**. It needs two blocks of room and shows its address on the four sides of its upper half: the first glyph faces north, then east, south and west. The four glyphs are also shown in the right order at the top of the Starstone's screen.
2. Right-click any Starstone and enter the address of the stone you want to reach, by clicking the glyphs or typing the letters. Backspace erases, Enter travels. An address never has the same glyph twice.
3. If the Standard Galactic Alphabet is hard to remember, you can cheat a little by holding Shift to see Latin letters instead of glyphs, on the keys and in the stone's own address.
4. You arrive next to the other stone. The jump costs experience depending on the distance; without enough of it, the rest is paid with health, which can kill you.

### Travelling with a scroll

1. Use a **Blank Scroll** on a Starstone to inscribe its address. You get a **Star Scroll**.
2. Hold use to read the Star Scroll. It takes a moment, getting hurt interrupts it, and the scroll is used up.
3. Scrolls are free: they cost no experience.
4. Using a Star Scroll on another Starstone rewrites it to that stone.

### Who comes along

- The mount or boat you control, with everyone in it
- Mobs you hold on a lead
- Your wolves, cats and parrots nearby, unless they sit

### For server owners

- `/starstones list`, `/starstones find <address>` and `/starstones tp <address>` (operators only; addresses are typed in Latin letters)
- The settings are in `config/star_stones.json`: the experience cost, travel between dimensions, whether mobs on leads and pets travel, and BlueMap markers
- The entity tags `star_stones:teleporting_pets` and `star_stones:cannot_travel` decide which pets follow and which entities can never be taken along

## Recipes

| Item             | Recipe                                                                                     |
|------------------|--------------------------------------------------------------------------------------------|
| Starstone        | Amethyst Shard on top, Sculk + Echo Shard + Sculk in the middle, 3 Obsidian at the bottom  |
| Blank Scroll (2) | 2 Paper + Amethyst Shard + Ender Pearl, anywhere in the grid                               |

## Requirements

- Fabric Loader
- Fabric API
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional, for the config screen)

The mod is needed on both the server and the client.

## Integrations

All optional; each works when the other mod is installed.

- [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) and [World Map](https://modrinth.com/mod/xaeros-world-map): waypoints for the Starstones you placed, used or arrived at
- [JourneyMap](https://modrinth.com/mod/journeymap): waypoints for the Starstones you placed, used or arrived at
- [BlueMap](https://modrinth.com/plugin/bluemap): markers on the web map where Starstones stand, without their addresses
- [Carry On](https://modrinth.com/mod/carry-on): a Starstone you carry keeps its address

## AI Disclosure

I used AI to help me write the code for this mod.

## License

The code and assets are MIT licensed. See [LICENSE](LICENSE) for details.

## Credits

Created by BSHarou
