# Mods

## Settled

### M1 What is in the pack

A mod is in when a player meets it by walking through the country. One that decides how a player fights, crafts, heals or travels waits until a decision asks for it.

| Group | Mods |
|---|---|
| Land | Tectonic, Terralith, Geophilic, Terraphilic, Streams: Reflowing |
| Places | Towns and Towers, ChoiceTheorem's Overhauled Village, Dungeons and Taverns with its ancient city, outpost and mansion overhauls, Structory, Explorify, YUNG's Better desert temples, dungeons, jungle temples, mineshafts, ocean monuments, strongholds and witch huts, YUNG's Bridges; Sparse Structures spreads them, Lootr gives each player their own chests, Structure Layout Optimizer and Async Locator Refined keep them fast |
| Animals | Naturalist, Wilder Nature, Respawning Animals |
| Sky and ground | Serene Seasons, Auroras, Distant Thunders, Particle Rain, Windy, More Darkness, Snow! Real Magic!, Soft Imprints, The Roads More Travelled |
| Carried | Nomadic Tents, Sophisticated Backpacks |
| Look | Sodium, Iris with Complementary Reimagined and Euphoria Patches, Distant Horizons with SeedGen, Entity Model Features and Entity Texture Features with Fresh Animations, 3D Skin Layers, Not Enough Animations, LambDynamicLights, Particular Reforged, Subtle Effects, Wakes Reforged, Entity Culling, More Culling |
| Sound | AmbientSounds, Reactive Music, Sounds, Sound Physics Remastered |
| Comfort | JEI, Jade, AppleSkin, Mouse Tweaks, Inventory Sorter, InvMove, Controlling, Default Options, Enchantment Descriptions, Pick Up Notifier, Immersive Hotbar, Immersive UI, Chat Animation, Travelers Titles, Shoulder Surfing Reloaded, Simple Voice Chat, Ping Wheel, What Are They Up To, Sit |
| Speed | C2ME, Lithium, ModernFix, FerriteCore, ImmediatelyFast, ScalableLux, Noisiumed, Dynamic FPS, Packet Fixer, spark |

The rest are libraries these need. Structory cannot leave the pack while the trip uses its tower and its mine head (`travel.md`, T8), so the Wayfarer mod does not load without it.

### M2 What does not work, whatever the design

| Mod | Why |
|---|---|
| Moonrise | Its own page calls it incompatible with C2ME, which the world generation rests on |
| More Mob Variants: Renewed 1.0.0, ParCool 4.0.1.0 | Crash a dedicated server at startup |
| RoadWeaver 2.3.1 | Its page says it does not work with Tectonic 3 |
| Atmospherics, Visual Effects+, Shine, True Darkness and other fog, sky and light mods | The shader draws all of it, and they show nothing or fight it |
| Particle Core 0.3.3 | Measured with and without it on the minimum machine: no gain |
| Camera Overhaul | The user tried it and disliked the view swaying |
| A second biome rewrite beside Terralith | Two of them fight over the same lands |

### M3 The minimum machine

The target is 60 frames a second on average on Low without the shader, on an RTX 2070 Super laptop with an i7-10750H and 16 GB of memory at 1920 by 1080. It has not been measured on the island yet. Every step of the Preset in Video Settings keeps the far view, since it is what makes the country feel vast.

## Open

None.
