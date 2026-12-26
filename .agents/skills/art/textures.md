# Textures

**Pictures.** A name such as `banding` is a picture from Blockbench's *Minecraft Style Guide*: fetch it with `scripts/look.py blockbench banding` and `read` the path it prints. In those pictures a green tick marks the right way and a red cross the wrong one. A vanilla name such as `item/stick` is drawn by `scripts/look.py show item/stick`.

## Palette and ramps

What vanilla's 553 static item textures and 527 opaque block textures measure:

| | Items | Blocks |
|---|---|---|
| Colours per texture | median 10, most 6-16 | median 9, most 5-16 |
| Shades per material ramp | median 5 (4-9) | median 6 (4-10) |
| Hue shift, darkest to lightest | median 4°, a quarter over 15° | median 5°, a quarter over 13° |
| Lights, against the darks | a touch warmer and about 6 points less saturated | the same |
| Value step between neighbouring shades | about 6 % | about 4 % |
| Value from darkest to lightest | about 42 % | about 29 % |

Building a ramp:

1. Pick the midtone, the colour the material is from a distance.
2. Add one shadow and one highlight, and shade the form with those three before anything else.
3. Add shades between and beyond them in even steps.
4. Turn the hue a few degrees with each step darker, either way round, whichever looks better. Lights lean warm and a little less saturated. A straight ramp, value only, is right for stone, plain iron and much of vanilla's wood: oak planks stay within 36-40° of hue.
5. Keep a step between the darkest and the lightest colour wherever they meet. Glints on metal and gems are the exception.

Vanilla ramps to reuse, dark to light:

| Material | Ramp |
|---|---|
| Wooden handle (`item/stick`, every tool) | `#281e0b #493615 #684e1e #896727` |
| Oak planks | `#67502c #7e6237 #967441 #9f844d #af8f55 #b8945f #c29d62` |
| Spruce planks | `#553a1f #5a4424 #614b2e #70522e #7a5a34 #82613a #886539` |
| Stone | `#686868 #747474 #7f7f7f #8f8f8f` |
| Iron (`item/iron_ingot`) | `#353535 #5e5e5e #727272 #828282 #a8a8a8 #d8d8d8 #ffffff` |
| Leather (`item/leather`) | `#3d1c10 #542716 #893b25 #9e492a #c65c35 #d76b43` |
| Bread crust (`item/bread`) | `#3f2e0e #4c3811 #574114 #654b17 #8c661e #a27924 #bc8927` |
| Dirt | `#593d29 #79553a #966c4a #b9855c` |

Things of one material share its ramp, so a wooden handle, a wooden lid and a wooden bowl read as one wood.

Pictures:
- `hsv`: hue as a ring, saturation across, value down.
- `hue_shifting`: one lump with a straight ramp on the left and a hue-shifted one on the right, the ramps beneath.

## The faults

| Fault | What it is | Picture |
|---|---|---|
| Banding | Shades lined up in parallel stripes along an edge or round a corner; shows the pixel grid and flattens the form | `banding`: a diamond sword, clean and banded |
| Pillow shading | Shades laid in rings from the outline inward, ignoring where the light comes from | `pillow_shading`: a bucket |
| Pancake shading | All light on one side and all shadow on the other, ignoring the form between | `pancake_shading`: an apple |
| Jaggy or blurred edges | A curve with no in-between pixels at its kinks, or in-between pixels everywhere until it blurs | `anti_aliasing`: an egg with just enough anti-aliasing (tick) and none (cross) |
| Jaggies in lines | Steps of uneven length in a straight line or a curve; a curve's runs must grow and shrink steadily | `jaggies`: lines and circles, uneven (cross) and even (tick) |
| Unneeded dithering | Checkerboard pixels where nothing is rough, or spread over too much of the surface | `unnecessary_dithering`: a smooth pod and a checkered one |
| Noise | Brush or filter speckle that adds no information | `noisy_texture`: three gold-yellow blocks with deliberate patterns (ticks), one of brush noise (cross) |
| Mixels | Pixels of two sizes, from drawing on an upscaled texture | `texture_mixels`: a sphere drawn at one pixel size and at two |
| Lone pixels | A pixel touching none of its own colour; distracts unless it is a deliberate glint | - |
| Stairing and false lines | Gaps whose pixels each step back onto the last, or separate details lining up into a line that is not there | - |
| Thin high-contrast lines and hard rectangles | A 1-pixel line of strong contrast, or a rectangle left square; vanilla thickens the one and breaks up the other | - |
| Flat patches | A large area of one colour on a natural material, which reads as plastic | - |

`dithering` shows dithering done right: a lump whose two colour clusters interlock along their border.

## Blending by material

Smooth materials blend with anti-aliasing, rough ones with dithering.

| Material | Blending |
|---|---|
| Smooth metal | Anti-aliasing only, a short contrasty palette; in an item the faces in shade keep a lighter outline, as light reflected back |
| Rough metal (raw ore, anvils) | The same light as metal, dithered |
| Gems | Like reflective rock, not glass: anti-aliasing only, the shaded faces as on metal |
| Raw stone | Dithered; linear dithering where the stone has a grain |
| Polished stone | Some dithering, more anti-aliasing |
| Cobble and rubble | Dithered; linear only where the stones lie in rows |
| Wood | Linear dithering along the grain, little else |
| Leaves | Never dithered |
| Flowers and foliage | Dithered or anti-aliased, as rough or smooth as the surface |
| Sand, gravel, powder | Heavily dithered, no large single-colour area |
| Slime and honey | Anti-aliasing only |
| Cloth and paper | Anti-aliasing; cloth more linear |
| Skin and leather | Mostly anti-aliasing, dithering as rough as the hide |
| Fur, hair and wool | Linear dithering laid as strands |
| Bone | Anti-aliasing, a little linear dithering at colour changes |
| Round bars (iron bars, rails, sticks of TNT) | Shade along both sides, a highlight near the middle |

## Items

The four steps, shown in `item_creation` (an emerald):

1. Draw the shape in the midtone and give it a markedly darker outline.
2. Add one highlight and one shadow, light from the top left, and shade the outline with it: lighter on the top-left edges, darkest bottom-right.
3. Add the rest of the palette.
4. Add the surface: translucent and smooth for the emerald; elsewhere roughness, cracks, folds or dirt.

What vanilla's items share:
- **Size**: a median 14 by 14 pixels, about half the canvas filled. Half touch the canvas edge and most of the rest keep a 1-pixel margin, so no item is drawn small in the middle.
- **Outline**: about half as bright as the inside.
- **Transparency**: none semi-transparent.

The pose follows the thing (`show item/iron_pickaxe item/bread item/iron_ingot item/water_bucket item/leather`):
- **Tools and weapons** lie on the diagonal, handle bottom-left, head top-right.
- **Food, ingots and fish** are turned a little to show a top as well as a side.
- **Buckets and bottles** face front.
- **Hides and cloth** lie flat.

A generated item is extruded in the hand: every opaque pixel becomes a cube 1/16 deep whose sides take the edge pixels' colour, so a stray pixel is a stray cube.

## Blocks

- **Tiling first.** A block must look right alone and as a wall. `block_tiling` shows a sandstone wall with one tile marked; a bright patch repeating across it is the fault to hunt. Lay the texture 3×3 (`show --tile`) with two or three shades, before shading, and again as the shading goes in.
- **Even light.** No gradient across the tile and no single standout feature (one large crack, one bright stone), which repeats into a grid.
- **Low contrast for blocks that cover ground.** Vanilla's blocks spread a median 0.08 in brightness (stone 0.04) over a range of 0.27; ores, decoration and things meant to stand out take more.
- **Vanilla's structures** (`show block/oak_planks block/oak_log block/oak_log_top block/bricks block/iron_ore block/glass`):
  - Planks: four boards of 4 pixels, each with a dark line beneath, the seams staggered.
  - Log side: vertical bark.
  - Log top: square rings inside a border of bark.
  - Bricks: staggered courses.
  - Ore: clusters on the stone, each lump lit top-left and shaded bottom-right, each ore a shape of its own.
  - Glass: a 1-pixel frame, two short diagonal glints, the inside clear.
- **Reuse.** An ore is stone with ore on it, a crafting table is planks, a furnace front has a cobblestone frame. Build on the existing texture rather than redrawing it.
- **The average colour.** From a distance mipmaps shrink a block to its average colour, which must still read as the material and sit well beside its neighbours. Mojang made dripstone brown because brown is neutral like stone and sits with sand and dirt.
- **Tinted blocks** (grass, leaves) are drawn in greys; the biome gives the colour.
- **Random rotation.** Vanilla's dirt, sand, grass tops and netherrack turn at random per position in their blockstates, and stone mirrors, so repetition breaks up. Only a texture with no direction can take it; planks, logs and bricks cannot.

## Entities

- **Box UV.** Each box unfolds as in `box_uv`: top and bottom above, then a side, the front, the other side and the back in a row. North, the front, is where the face goes.
- **Light from above and in front.** The top and front are brighter than the bottom and back, within each face and from face to face. Vanilla's pig head: top 0.70, bottom 0.46.
- **The steps** (`entity_creation`):
  1. Make a template.
  2. Sketch where the colours go, with one shadow and one highlight.
  3. Add shades.
  4. Define the material by moving clusters of shades, and clear out banding.
- **Every face** is textured, the underside too: animation shows it.
- **Colours**: vanilla's entity textures use a median of 18 (pig 12, fox 11).
- **Faces** have few pixels and must carry the character. Mojang calls it "ugly cute": the pig's crossed eyes, the cow's dumbfounded look, the illagers' heavy brows.
- **Worn clothing** follows the player's skin layout on boxes set slightly out from the body. Vanilla's leather is drawn in greys and tinted.

## Animation

Animate only what would move calmly where it is: Mojang animates underwater plants but leaves land foliage still, since moving it all would be too busy. Keep the motion slow and small.

| Vanilla texture | Frames | Ticks a frame | Blended |
|---|---|---|---|
| Prismarine | 4 | 300 | yes |
| Campfire log (lit), sculk | 4 | 20 | yes |
| Command blocks, crimson and warped stems | 4-5 | 10 | yes |
| Lantern, magma | 3 | 8 | lantern no, magma yes |
| Sea lantern | 5 | 5 | no |
| Kelp, seagrass, campfire flames | 8-20 | 2 | no |
| Fire, nether portal, flowing water | 32 | 1 | no |

A slow pulse takes 10 to 20 ticks a frame and is blended; only fire and portals flicker at one tick. Vanilla animates no item through its texture: the compass and the clock change models.
