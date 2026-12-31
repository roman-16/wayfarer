# World

## Settled

### W1 One island, then deep ocean

- **The land** covers the area of a 16,384-block circle on every seed: one big island with a coast broken by bays, sounds and islets. Past it, deep ocean to Minecraft's own world edge. Sprinting from coast to coast in a straight line takes about 50 minutes.
- **A world begins in the middle of the island,** on land.
- **How it is made:** the mod wraps Tectonic's raw continents (`tectonic:noise/raw_continents`, `IslandShape`) where the game wires the noise. Over the middle it lifts the value by `lift`; from `inner_share` to `outer_share` of the radius it falls to `-sink`, the distance bent by two noises (`island_warp`, `island_detail`) so the coast is never round; past `outer_share` and past `edge_blocks` from the centre it is held at the sea floor over the last `rim_blocks`. The first time a world is used its land is measured and the shape scaled so the land covers the target area, divided by `dry_share` for the rivers and lakes in it. The numbers live in `balance.toml` `[world]`.
- **Tectonic** (`pack/config/tectonic.json`) runs with its own caves, `continents_scale` 0.1875 so the coast's features fit the island's size, its own islands off and the deep floor at -0.75, about 96 blocks down.

  | Seed | Land | Farthest land from the centre | Places, at most | One about every |
  |---|---|---|---|---|
  | 1 | 213 km² | 14,807 blocks | 154 | 1,175 blocks |
  | 2 | 210 km² | 15,935 blocks | 140 | 1,224 blocks |
  | 3 | 216 km² | 14,901 blocks | 151 | 1,196 blocks |
  | 4 | 215 km² | 16,293 blocks | 143 | 1,225 blocks |

- **Edge cases:** a world made before a change to the shape keeps the chunks it has, so the change needs a new world; the far view grows from the same noise and shows the same land; the sea around the island has vanilla's monuments, wrecks and ruins.

### W2 Every climate

- Forest, plains, swamp, highlands, savanna, desert, jungle and snow lie on the one island, Terralith's lands among vanilla's. It gets colder towards the north and warmer towards the south, so a player can tell from the land which way they are walking (W5).
- Seasons turn by themselves: a year is 96 days of 20 minutes and a world begins in early spring. Nights are dark, blackest at new moon, with the shader and without.
- Twice as many animals graze the land as in vanilla, and wild ones come back to land hunted empty.
- **Edge cases:** Terralith's floating islands never grow, since they would hang over the open sea.

### W3 A place now and then

- Villages, taverns, ruins, camps, towers, temples, mines and strongholds stand six times as far apart as their mods and vanilla set them (`pack/config/sparsestructures.json5`), so a walk goes a long way through open land before something stands there. Strongholds and ancient cities keep vanilla's distances, so the End stays within reach.
- **Edge cases:** the numbers above count every spot a place may take; one whose ground does not suit it stays empty. Mines, dungeons and other places underground are not counted.

### W4 Eight regions of their own

- The island keeps its size. Each of the eight shards has a region with a climate of its own, large enough for `travel.md`'s T3: forest, desert, coast, jungle, mountains, snow, the burned town's and the castle's.

**Why:** A player tells from far off which land they are walking into, and no two regions look alike.

### W5 Where the regions lie

- **All around the start.** The five regions whose beams stand from the first night (`story.md`, S2) lie in different directions, so there is a light on every side and no more than a third of the horizon stays dark. The game begins on the hill with the clearest view towards them.
- **Cold north, warm south.** The snow always lies in the north, the desert and the jungle in the south. The others lie where the land suits them: the mountains at a high peak, the coast at the sea, the forest in a wood, the burned town on level ground.
- **The castle stands in the middle,** 1,000 to 2,200 blocks from where the game begins. The team passes it between trips, trades there and gets to know it, and the last beam rises over a place they have known all game (`regions.md`, R8).

  | Region | From the middle |
  |---|---|
  | Castle | 1,000 to 2,200 blocks, 3 to 7 minutes of running |
  | Forest, desert, jungle, mountains | 3,000 to 5,000 blocks, 9 to 14 minutes |
  | Coast | 5,000 to 7,000 blocks, 15 to 21 minutes, where the open sea begins |
  | Snow, burned town | 4,500 to 7,500 blocks, 13 to 22 minutes |

- The middles of two regions lie at least 3,000 blocks apart, the castle's at least 2,500 from any other. All eight fit in every one of 64 worlds measured (seeds 1 to 64), and visiting them all is about two and a quarter hours of running.
- **Each region gets its climate from the mod,** and the land keeps the height it has. The forest is old spruce and dark oak, the jungle is hot and wet, the snow cold, and the burned town and the castle lie in open grassland. The numbers live in `balance.toml` `[layout]`. Every place follows from the world's seed alone, since every player's game grows the far view itself and has to find the same regions.
- **Edge cases:** where the land is steep or wet inside a region, what the mod builds there looks for another spot, and lakes and rivers stay; a world begun before a region was laid out has to be begun anew.

**Why:** A light on every side makes the first evening a real choice in every world. Cold and warmth are the one rule a player can work out alone, and it helps them find their way without a marker. A town that is passed all game matters when its fate is decided at the end.

### W6 The desert's land

- Some seeds have hardly any desert, so the mod grows one: it makes the climate there hot and dry, and dunes grow on dry and gentle land. Where it lies is laid out with the other regions (W5).
- Seeds 1 to 7: 84 to 88% of the region is dry sand.

**Why:** A region that a seed may lack cannot carry a story, and one that is laid over the land instead of beside it keeps the island in one piece.

## Open

None.
