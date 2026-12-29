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

- Forest, plains, swamp, highlands, savanna, desert, jungle and snow lie on the one island, Terralith's lands among vanilla's, and desert and snow can lie within a few thousand blocks of each other.
- Seasons turn by themselves: a year is 96 days of 20 minutes and a world begins in early spring. Nights are dark, blackest at new moon, with the shader and without.
- Twice as many animals graze the land as in vanilla, and wild ones come back to land hunted empty.
- **Edge cases:** Terralith's floating islands never grow, since they would hang over the open sea.

### W3 A place now and then

- Villages, taverns, ruins, camps, towers, temples, mines and strongholds stand six times as far apart as their mods and vanilla set them (`pack/config/sparsestructures.json5`), so a walk goes a long way through open land before something stands there. Strongholds and ancient cities keep vanilla's distances, so the End stays within reach.
- **Edge cases:** the numbers above count every spot a place may take; one whose ground does not suit it stays empty. Mines, dungeons and other places underground are not counted.

### W4 Eight regions of their own

- The island keeps its size. Each of the eight shards has a region with a climate of its own, large enough for `travel.md`'s T3: forest, desert, coast, jungle, mountains, snow, the burned town's and the castle's.

**Why:** A player tells from far off which land they are walking into, and no two regions look alike.

## Open

- **W5 Where the regions lie.** How the climates are laid out so that every seed has all eight, how far they lie from the middle and from each other, and how that is measured.
