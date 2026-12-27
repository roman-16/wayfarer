---
name: art
description: Design how anything in Wayfarer looks - item, block and creature textures, models and their animations, structures, rooms and camps, screens and the HUD - so it reads as if Mojang had made it. Use whenever something a player sees is added or changed.
---

# Art

Everything a player sees has to look as if it was always in Minecraft: the same pixel grid, the same light, the same few colours, the same plain shapes, and a reason for every detail. Detail is welcome; noise is not.

## Before making anything

1. **Know whose it is.** Its materials, colours and wear follow from who made it, how long ago, and what happened to it since. What `design/` does not say goes to the user first, through the `design` skill.
2. **Find its vanilla relatives.** Every new thing has a vanilla cousin to measure against: a sword beside a new blade, a zombie beside a new creature, a village house beside a new camp. Vanilla's own textures and models are in `mod/build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar` under `assets/minecraft/` (605 item, 1,061 block and 540 creature textures); look at them and their palettes with `look.py show` (below) before drawing, and reuse a vanilla colour before inventing one.
3. **Judge it in the game,** never as a file: put it in a world beside its vanilla relative (`/give`, `/setblock`, `/summon`, `/place`), and photograph both from every side with the driver's `shot`.

## Looking and measuring

`python3 .agents/skills/art/scripts/look.py <command>`, from the repository root, reads vanilla from the jar above and writes its pictures to `/tmp/wayfarer-art/`; open them with `read`. [textures.md](textures.md) and [models.md](models.md) hold vanilla's measured figures and name the Blockbench pictures that show each rule.

| Command | Does |
|---|---|
| `show item/iron_sword wayfarer:item/<name>` | Draws each texture enlarged over a slot's grey with its palette beneath, and prints the palette dark to light with hue, saturation and value |
| `show block/oak_planks --tile` | The same, laid 3×3 as a wall |
| `measure <texture>...` | Colours, ramp hue shift, black, transparency, and for an item its silhouette, outline and edge light, for a block its seams and contrast, each beside vanilla's figure |
| `blockbench [picture...]` | Downloads the pictures of Blockbench's *Minecraft Style Guide* that the references name |

A texture is named `item/stick` for vanilla, `wayfarer:item/<name>` for the pack's own, or by a path ending in `.png` for a draft. Vanilla's and Blockbench's pictures stay in `/tmp`: they are not the repository's to publish.

## The order of work

The same five steps make a building, a creature, an item or a screen, in this order, since a fault in an early step cannot be fixed by a later one:

1. **The feeling.** Say in one sentence what it should make a player feel (a burnt town: haste and grief; an old hall: age and awe), and gather two or three references, from real places, other games, builders and artists. Write down what each gives (a colour, a shape, a texture, a setting) and rebuild that in the pack's own way; never copy one whole.
2. **The shape.** Block out the silhouette before any detail, and place the big features first: a building's masses with its wheel, tower or stair down, a creature's outline and its one idea, a screen's panels and the place the eye lands first. Start from a plain shape and break it once or twice, a notch, a jut, a taller part, a rounded corner; a plain box is dull and a shape broken everywhere is noise. A rectangle near 1 : 1.6, such as 9 by 15, sits well. Measure against what the player knows: a door for a building, the player for a creature, a slot for a screen.
3. **The colours.** Choose the palette before placing a block or a pixel: each colour with a darker, a lighter and a washed-out neighbour, a shade between any two that meet so they blend instead of jumping, and the part that must read apart, a roof, a mane, a panel's frame, in a colour of its own. Keep contrast to what the eye needs; every colour shouting at once looks like 2011.
4. **The texture.** Mix the same colour's smooth and rough variants of the same material, planks and stripped logs, smooth stone and cobble, a clean and a worn pixel ramp; rough where wear reaches, at the edges, the bottom and the weather side, smooth where it is sheltered. At the player's distance every block and pixel is seen, so each has a reason; a harsh jump between two colours gets a few of the shade between, down to a button or a sign.
5. **The ground.** It belongs where it stands: a building in its land, with what feet and weather leave around it, coarse dirt, gravel, pebbles, fallen leaves, a path to its door, and something that moves, smoke, water, a banner, an animal; a creature in its land, its light and its sounds; a screen over the world, under the shader. Without it, the thing looks dropped into a field.

Through all five, fly off and turn round often: judge it from far, where only the silhouette and the colours count, and from the player's eye up close, and redo what jars the moment it jars.

## Until it looks good

A look is done when it looks good, not when it is there. The first version that technically works is a start: a dead animal made by tipping a live one onto its side still has open eyes, stiff legs and a breath.

- **Judge it where the player meets it.** Walk up to it at eye height, from every side and close enough to see the eyes, in its scene, not only in daylight.
- **Every part says it.** Go through the thing part by part, the limbs, the head, the eyes, the ears, the tail, the cloth, and ask what each would be doing in that state; one part left at its default gives the whole away.
- **Change the method, not the bar.** When a cheap way cannot get there, a mod's pose, a vanilla trick or a tilted live creature, build what can: a renderer, a model or a texture of the pack's own.
- **Look again after every change**, with screenshots set side by side, until nothing in them still reads wrong.

## Variety

Variety is the key. Anything a player meets more than once, people, buildings, walls, camps, the things on a shelf, is boring the moment it repeats, and the eye finds a repeat at once.

- **Vary what the eye reads first.** A set of things differs in silhouette, layout, pose, material, colour and wear, never only in a number: three copies of one house a block taller or shorter, or thirty dead in one pose in the same clothes with the same wound, are one thing repeated.
- **Vary on several axes at once.** People differ in build, age, clothes and their colours, wear (soot, tears, mud, blood) and pose. Buildings differ in footprint, floors, roof, the mix of their walls, openings, porches, chimneys, yards and fences, and in how far they have fallen. A wall has depth, a second and a third block, a trim and a break; a flat run of one block is never a wall.
- **Variety has to make sense.** It follows what happened in the place, never chance alone: everything lies where its story put it. In a town that burned at night most of the dead lie indoors, where they hid, some at the doors they tried to get out of, fewer in the streets where they fled; a house is burnt where the fire took it; a camp's gear lies where its people used it.
- **The body says what the text says.** A person's pose, place and wear show their state before anyone speaks: the dying sit propped up, grey and slow, the dead slump or lie where they fell, the frightened crouch at the back of the room. A pose never contradicts the scene's lines.
- **Judge the whole set.** Photograph many of them together, a street or a crowd, and ask whether any two could be swapped without anyone noticing; if they could, they are not different enough.

## Textures

- **The grid is sacred.** Blocks and items are 16 by 16 pixels; one pixel on the texture is one pixel on the model, never stretched or squashed. Never mix resolutions (mixels): no texture drawn at a higher resolution, and no model element smaller than one pixel.
- **Few colours, in ramps.** Build each material as a ramp from a midtone with one shadow and one highlight first, then a few more shades; shift hue and saturation a little between shades, not only brightness. Keep a texture to about ten colours, and reuse vanilla's own ramps for vanilla materials: iron is vanilla's iron, oak is vanilla's oak.
- **Light from the top left.** Items are lit from the top left; a creature's top and front are brighter than its bottom and back, face by face and across faces.
- **Draw, never brush.** Place every pixel on purpose with a pencil, a fill and an eraser; no soft brushes and no filter noise, since noise adds no information.
- **Avoid the classic faults:** banding (shades in lines that show the grid), pillow shading (shades in rings from the edge inwards), pancake shading (light on one side, dark on the other regardless of shape), the darkest colour touching the lightest without a step between, lone pixels, staircase jaggies on lines that should have an even step, and large areas of one flat colour on rough materials. [textures.md](textures.md) shows each beside its fix, with the ramps to reuse and how each material blends.
- **Items** fit inside 16 by 16 with a clearly darker outline, shaded to the top-left light, and read at a glance in a hotbar slot: the silhouette carries the idea, the inside only the material. Tools and weapons lie on the diagonal, handle at the bottom left, as vanilla's do, and a tool's handle is vanilla's stick unless its maker used something else.
- **Blocks** look right on their own and tiled: check every block texture on a three by three wall early, with only two or three shades, and keep checking while shading; any repeat the eye can find is a tiling fault.
- **Creature textures** use box UV, unwrapped by the model, with north as the front.
- **Skins use both layers.** The outer layer (hat, jacket, sleeves and trousers), drawn half a pixel off the body, lifts what stands proud of it: hair and beards, collars, coats, shawls, aprons, belts, cuffs, boots and torn flaps, so a person has depth as vanilla's own skins do. It stays empty only where nothing stands out.

## Models

- **Few elements.** The model gives the shape, the texture the detail; keep the element count as low as the thing allows while it stays recognisable: vanilla's block models have a median of 2, none more than 16. [models.md](models.md) shows each rule here in a picture and holds the block and item model format's limits.
- **Plain shapes.** A round thing is one box (a barrel, a log, a pumpkin); a slant is one rotated element, not a staircase of small ones; neighbouring elements are never rotated to fake a curve. Small parts are a plane with transparent pixels rather than many tiny boxes.
- **Proportions tell character.** A block is 16 pixels, a metre; the player is bulkier than a person, so what they use is sized for them. Small things stay visible before they stay to scale. A big head on a small body reads as harmless, a heavy torso and arms as strong, a long thin body as wrong.
- **Simplify to the idea.** Mojang removed the phantom's mouth because it did nothing in play and looked like a sock puppet; every part of a creature must earn its place by showing what it does. Start from the creature's job in the story and its threat, then give it one clear idea: the warden is blind and hunts by sound, so its face has no eyes and its chest has the souls it hears with.
- **Silhouette first.** A creature must be known by its outline alone, at a distance, at night.
- **Animation is plain and readable.** Vanilla-like motion is a few bones swinging on sine curves, limbs opposite each other, a slow idle breath; no flourishes. Loops close cleanly, and the pack's Fresh Animations sets the bar for how lively a vanilla creature may be.

## Structures, rooms and camps

- **Massing first.** Before a single detail, shape the volumes: a main mass and two or three smaller ones at different heights, a third to a half of the main one's size, so the outline reads against the sky. A single box is never a building.
- **One hero.** Every structure has one focal point, the gate, the tallest tower, the altar, clearly bigger or brighter than the rest, and detail thickens towards it. Leave calm wall between detailed parts so the eye can rest.
- **Depth makes shadow.** Never put walls and pillars in one plane: pull the frame one block out, set windows and doors one block back, give roofs an overhang. Keep a roof's edge thin with slabs and stairs so it never looks thick, and let the side turned from the sun take the darker blocks. Stairs, slabs, trapdoors, walls, fences and panes add depth of less than a block. A wall over about 8 blocks without a pillar, band or recess looks empty.
- **Odd widths.** Wall runs of 5, 7 or 9 blocks have a centre for a door, a window or a roof peak; an even width has none.
- **Every block is what the thing is made of.** A tent's canvas is wool, a charred wall is dark wood, a people's hall is lit by lamps and candles; a block is never chosen for its colour or texture alone when what it is says otherwise (mushroom stems as canvas, dirt in a plank wall, froglights in a desert hall).
- **A palette of three to five, each with a job.** A base for the bulk, a darker block for recesses and shadow, a texture block mixed in at about one in four, a trim block, and one accent kept under a tenth of the faces. Blocks share an undertone; stretch one material through its stairs, slabs, walls and cracked, mossy, chiseled and polished variants before adding another. Depth comes from value contrast, not more colours. Mix a material's blocks by coherent noise, so neighbouring blocks agree instead of speckling.
- **Mark the way in.** The land before a door meets its floor level, with steps cut where the slope needs them.
- **Ground it.** A structure sits on its land: foundations reach down into the slope, the palette uses the land's own stone and wood, and paths and pieces follow the ground the way a village's do; nothing floats or sits on a flattened square.
- **Wear tells time and story.** Weather where weather reaches: moss and cracks on the low, damp, shaded and north-facing parts, sound blocks high and sheltered. Break a ruin where it would break, the roof and the tops of walls first, and drop the fallen blocks below it; let roots, vines and a tree grow through what has stood longest. Keep the shape symmetric but the wear never mirrored.
- **Every room was used.** A room shows what happened in it: who lived there, what they left, why they left. Loot and books sit where their owner would have put them.
- **No two alike.** A place built from repeated pieces gives every piece kind variants that differ in what the eye reads first, as Variety asks, and turns them to face their street, so neighbours never match.
- **Gameplay first.** YUNG builds his structures for the way through them: more than one way in, places to be clever, rewards for the bold. A structure is a place to play before it is a picture.

## Screens and the HUD

The interface is vanilla's: its panels, buttons, slots, font and greys. A new screen is built from vanilla's own parts and judged beside a vanilla screen, by screenshot, at interface scales 2, 3 and 4, over snow at noon and in the dark.

## Checklist

Before calling a look done, beside its vanilla relative:

- Would a player believe Mojang made it, on the screen as in the world?
- Up close, from every side, does every part read as what it is, and does it look good, not only present?
- Seen many together, could any two be swapped unnoticed, and does where each stands make sense for what happened there?
- Does it read at a glance: an item in its slot, a creature by its outline at night, a structure by its silhouette from far off?
- Does `look.py measure` put a texture within vanilla's figures, or is there a reason it stands apart?
