# Wayfarer

A modpack of wide open country on one big island, for Minecraft 1.21.1 on NeoForge, for one to four players. Its story and mechanics are open, and `design/` is where they are decided.

## The rules of the pack

- **The design decides.** `design/README.md` says what is settled and what comes next. Build only what is Settled there; a gap found while building goes back to Open in its document, never decided in code. Design work runs through the `design` skill.
- **Mods wait for the design.** A mod that decides how a player fights, crafts, heals or travels goes in only once `design/` asks for it. The mods in the pack now are what a player meets by walking through the country (`design/mods.md`).
- **The world's shape is measured, not guessed.** A change to `balance.toml` `[world]`, `pack/config/tectonic.json` or `pack/config/sparsestructures.json5` is drawn with `just shape 1 2 3 4` before it is kept, and its maps judged against `design/world.md`.
- **Nothing hangs over the country.** Terralith's floating islands stay cut (`no_floating_islands.json`), since they would hover over the open sea.
- **Everything looks like Minecraft.** What the pack adds wears vanilla's look, made with the `art` skill.
- **Every number lives once,** in `balance.toml`, which the mod reads from its jar. A number that tunes something is a power of two or a sum of two such; a number that means something stays as it is, such as time people read or a fact about vanilla or a mod.
- **Every mechanic has its edge cases.** What a player may do while it runs is part of its design: walk off, log out, die, reload the world, or a teammate doing the opposite. A design entry, a plan and a build name each of them and what happens.
- **Singleplayer and server behave the same.** Rules live in the mod jar or in `pack/config`, never in a world save or a client-only setting.
- **The dashboard follows the design.** `.desktop/pane/` is this repository's tab in the desktop's page. It reads tables from `design/`, `CHANGELOG.md` and the playtest checklist by their headings and by the names of the side quests, enemies and finds in them, so renaming one changes `app.js` or `content.js` there too. The story, the regions and the mechanics it tells in `content.js`, each picture a webp in `pictures/`.

## Checking the work

The gates are `just lint`, then `just test` (the game tests beside the headless boot). `just gametest <words>` runs only the game tests whose batch or name matches, in seconds, and `just imports` completes the imports of changed Java files. The `finish` skill runs them over everything uncommitted before a commit.

`CHANGELOG.md` names the version, and a push to `main` whose newest dated section has no published release publishes it: every friend's instance takes it on its next launch. Cut a section only on the user's word.

Opening a world from 1.x in this pack damages it, since most of its mods are gone, so the next release is 2.0.0.

## Seeing the game

Every driver step returns the moment its effect is done, and one that makes no progress for 60 s fails the batch and says where it stuck. `wait <ticks>` is only for watching something that has no end. Code that knows something failed says so in one line, `<what> failed: <why>`.

```console
$ python3 scripts/client.py start --fresh     # a fresh survival world; --seed <n>, --world <save>, nothing for the title; --mode shipped for the shader and the far view; --visible for the user's screen
$ python3 scripts/client.py run seen '/time set noon' 'shot meadow'
$ python3 scripts/client.py swap              # compile and swap changed code into the running client
$ python3 scripts/client.py checkpoint <name> # keep a copy of the open world; restore <name> opens it again
$ python3 scripts/client.py still             # noon, no mobs, no weather, no HUD, for pictures
$ python3 scripts/client.py talk --with BAKER 'eat' 'lord'  # right-clicks a person and plays the talk to its end, answering with the answers that hold these words
$ python3 scripts/client.py sheet a b         # joins the shots a and b into one picture
$ python3 scripts/client.py stop
$ python3 scripts/server.py start --fresh     # the dev server, which prints its port; run '<command>', swap, stop
```

Each π session drives games of its own in `build/clients/<n>/` and `build/devservers/<n>/`, with its own ports; a shell outside π, `just play` and `just devserver` use `build/client` and `build/devserver`. The client runs muted on a hidden 1920 by 1080 screen (gamescope from the system, never from devbox, since it loads the graphics driver's own libraries).

| Step | Does |
|---|---|
| `/<command>` | Runs a command as the player and returns once the server has run it, with its replies under `chat` |
| `answer <n>` | Gives the nth answer of the talk on the screen |
| `seen` | Health, food, biome, time, weather, the action bar, the talk and its answers, the hotbar, the game mode and the open screen |
| `screen` | The open screen's class, title and widgets with their centres |
| `shot <name>` | A screenshot of the next drawn frame, into the game folder's `screenshots/` |
| `press <text>` | Clicks the active button whose label holds the text |
| `click <x> <y> [right]`, `drag <x1> <y1> <x2> <y2>`, `scroll <x> <y> <notches>`, `point <x> <y>` | The mouse on the open screen, at GUI coordinates |
| `key <name>` | `inventory`, `perspective` or `escape` in the world; `left`, `right`, `enter`, `escape`, `space`, `tab` or a letter on a screen |
| `hold <key> <ticks>\|on\|off` | Holds `forward`, `back`, `left`, `right`, `jump`, `sneak`, `sprint`, `use` or `attack` |
| `attack`, `use`, `slot <n>`, `face <yaw> <pitch>`, `close` | A left-click, a right-click, a hotbar slot, a facing, back to the world |
| `walk <x> <z>` | Walks straight to the column, jumping when blocked |
| `join <address>` | Leaves the world and joins a server |
| `graphics <step> shaders on\|off` | Picks a step of the Preset (`low`, `medium`, `high`, `ultra`) and the shader |
| `far` | Waits until the far view is drawn (`--mode shipped`), 3 to 15 minutes around a new spot |
| `bench <seconds>` | Turns the camera once around and returns the average and lowest frames a second |
| `pos`, `log`, `save`, `scale <n>`, `gui on\|off`, `particles all\|decreased\|minimal`, `wait <ticks>`, `quit` | Where the player stands, warnings and errors since the last `log`, saving, the interface scale, the HUD, the particles, a watch, quitting |

Dev runs also have `/wayfarer pretend join|leave <name>`, a silent teammate for whatever needs a team, and `/wayfarer worldgen` (below). `/wayfarer trip tower|bridge|grave|dragon` puts that part of the trip ahead and the player before it, `trip walk <blocks>` moves the player towards the beam, and `trip where` lists what stands where. `trip hut` puts the player before the old woman's hut, `trip town <floor>` on a floor of the Diggers' town, and `trip at <x> <y> <z>` anywhere in it, counted from the middle of its first floor as `Streets` draws it; while the land there is still being made they say so and have to be asked again. In the desert, `trip desert` puts the player at its edge, `trip camp` before the Singers' camp, `trip worm` 40 blocks before the worm, `trip inside <0-156>` that far inside it (the caravan at 48, the lake from 78 to 114, the shard at 145), and `trip oasis <1-4>` takes the shard and shows that stage of the village the Singers build; `camp` and `oasis` have to be asked again too. `trip stage`, `trip raven` and `trip wolf` bring the three of the second trip, `trip king`, `trip meadow` and `trip horse` those of the third, and `trip rise` calls the king by day. At the coast, `trip coast` puts the player on the cliff and has to be asked again while the village goes up, `trip below <blocks>` on the path that far from the table, `trip house <beds>` builds a plain house on the next plot, and `trip fall` takes the shard. In the jungle, `trip temple` puts the player before the temple and has to be asked again while its place is looked for and while it goes up, `trip room <1-5>` before one of its rooms with a rope (5 is the top), `trip spot <1-4> <along> <up> <out>` at a place counted from a room's side (along 16 is where the room starts and -16 where it ends, out 18 to 29 the lane), and `trip rebuild` paints it anew after a change to `Temple`. `trip cellar`, `trip archer`, `trip drawing` and `trip embers` bring what the fourth trip has. In the mountains, `trip library` puts the player before the library's door and has to be asked again while its peak is looked for and while it goes up, `trip library <right> <up> <out>` at a place counted from the middle of its tower (the stove at 4 2 -5, the telescope at 0 11 1, the draughty door at 0 1 -19), `trip up <blocks>` that far up the way, which has to be asked again while that part is laid, `trip cave <1-2>` before a cave, and `trip rebuild library` paints the library and the loaded parts of the way anew after a change to `Library` or `Trail`. `trip friend`, `trip giant` and `trip agreement` bring what the fifth trip has. In the snow, `trip lake` puts the player before the first cold fire and `trip glen` before the Frost Folk's, and both have to be asked again while their place is looked for and while it goes up; `trip den <1-5>` puts the player in an air cave under the ice (5 is beside the shard), and `trip rebuild snow` paints the loaded parts of both anew, the valley white. `trip smithy` and `trip village` bring what the sixth trip has: `trip village square|field|cart|tower|own` puts the player before the mayor, the boar, the merchant's cart, the gap in the tower or the player's own house, `trip village grow` makes it morning with the next piece built, `trip village night` lets the dragon come tonight, and `trip rebuild village` paints it anew. In the burned town, `trip burned` puts the player at its edge and has to be asked again while its place is looked for and while it goes up, `trip burned square|hall|top` before the tower, by the rope in its hall or beside the bell, `trip burned home <0-19>` in one of the new houses, `trip burned rises` makes its beam rise, so the town is built up overnight or while nobody is near, `trip burned soft <1-2>` makes the bell as soft as after that many dives, `trip burned truth` tells the player whose voice it is, and `trip rebuild burned` paints its middle anew. `trip count`, `trip sisters` and `trip nest` bring what the seventh trip has. At the castle, `trip castle` puts the player before the gate and has to be asked again while its place is looked for and while it goes up, `trip castle market|bakery|inn|court|hall|top` at that place, `trip castle floor <0-2>` on a floor of the castle, `trip castle home <n>` in one of the houses, `trip castle rises` makes its beam rise, so the lord is back, `trip castle lord` puts the player before him and says what he does at this hour (supper from 11,500, the night from 16,500, the court in the morning after a supper), `trip castle supped` makes yesterday the day of the supper, `trip castle man` lets the man in grey have told how the guards change, `trip castle crown` hands over the crown, `trip castle fate spared|leaving` decides about the town (an empty one burns the next night from 14,500 while somebody is near), `trip castle flight` puts the player to sleep and into the air, and `trip rebuild castle` paints the town anew. `trip fever`, `trip healer` and `trip circle` bring what the last trip has. `trip end` takes every shard and makes it evening, `trip end left <0-8>` leaves that many behind, `trip end fire` lights the last fire and lets the dragon come, `trip end lake` makes a still pond ahead for the reflection, `trip end fight` sends the dragon to the nearest wood, where `trip end wood` puts the player once it is found and `trip end dragon` says what the dragon does, `trip end eyes`, `killed` and `sees` end the story that way, `trip end visit` brings the dragon to the fire as a friend, and `trip end where` names the grave and the missing pieces. The worm neither hears nor throws a creative player. The riders, the guards, the archer, the knight, the king, the giant, the boar, the sisters, the lord, the dragon in the last fight, the reflection, the cold under the ice and the void leave a creative player alone; the wind does not. To people a spectator is nobody: they neither come nor go about their day for one, so a picture of them is taken in creative.

## Mods

- `packwiz modrinth add <slug>` from `pack/` adds a mod; CurseForge only for one that is not on Modrinth. packwiz marks a mod for both sides unless Modrinth says otherwise, so one the server never needs gets `side = "client"`.
- A mod's config in `pack/config` holds only the keys the pack changes; the mod fills in the rest itself.
- Every key a mod adds is entered in `pack/config/defaultoptions/keybindings.txt`, unbound unless a player needs it. A key's name is copied from a dev client's `options.txt`, since a name guessed from the mod's code binds nothing.
- A mod's chat greeting or starting item is switched off, in its config where it has one, else by overriding its data, as `data/terralith/function/toast.mcfunction` does.
- A mixin into another mod's class that names client classes is a client mixin: as a common one it makes a dedicated server load those classes and crash. `just boot` fails on one.
- On a server every player's game grows the far view itself from the seed (Distant Horizons SeedGen), out of its own copy of the world generation, which the `SeedGen*` mixins make match the server's. After a change to a terrain mod or its config, `/wayfarer worldgen` in a client started with `--mode shipped` must report 0 entries differing; the game tests run without the far view and cannot see it.
- Two mods log harmless errors on every start: Nomadic Tents a parsing error for each of its recipe advancements, Dungeons and Taverns two advancements without a parent, which `scripts/boot.py` lets pass by name.
- A structure of the pack's own carries the tag `streamsreflowing:always_generates`, since a stream in its footprint silently cancels it otherwise.
- Where the regions lie follows from the world's seed alone (`region/Layout`), since every player's game grows the far view itself and has to find the same regions. It reads only cheap noise and changes only the climate, never the height of the land.
- Inside the hollow of the coast's village a mixin keeps water from spreading (`coast/Tide.holdsBack`), so a block of water stands there on its own instead of flowing.
- The rope, the wind, gliding and sliding work on the player's own client (`client/Swinging`, `client/Winds`, `client/Gliders`, `client/Sliders`), which no game test runs, so a change to one is tried in a client.
- The Roads More Travelled turns worn sand into `trmt:eroded_sand`, so what counts as sand is the tag `wayfarer:worm_hears`, not `#minecraft:sand`.
- `Land` asks the generator for the height of land that is not made yet, which costs milliseconds a column: a search over it runs in the background, since on the server thread it stops the game for everyone.
- An exception while a structure is painted hangs world generation without a word on the screen, so `ForestTests` paints the whole town in every direction.
- Villagers can be asked the way (`trip/Asking`), so a new place on a walk gets its line `ask.wayfarer.near.<kind>`, and a change to what becomes of a region its sentence in `end/Recaps`.
- NeoForge's version moves only with a major release, since packwiz's installer cannot change the loader of a Prism instance.
