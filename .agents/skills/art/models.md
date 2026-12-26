# Models

The rules are in the skill's Models section. This file holds vanilla's figures behind them, a picture of each, and the limits of the block and item model format.

**Pictures.** A name such as `round_shapes` is a picture from Blockbench's *Minecraft Style Guide*: fetch it with `scripts/look.py blockbench round_shapes` and `read` the path it prints. A green tick marks the right way, a red cross the wrong one.

## Vanilla's figures

- **Element count.** Vanilla's 308 block models with elements of their own have a median of 2, a tenth more than 8, none more than 16.
- **Planes.** 39 % of all their elements are flat planes, two faces with transparent pixels. Mojang made dripstone two crossed planes, like a plant, because stacked cubes were "too much detail, too literal": the shape is drawn *in* a box, not built *from* boxes.
- **Rotations.** 77 models rotate an element, always by ±22.5° or ±45°.
- **Thinner than a pixel** only where the real thing is: tripwire is 0.25 pixels, a pressed plate 0.5.
- **Inflated boxes**, set slightly out from the pixel grid, appear only as overlays over another box: armour and a skin's outer layer.

## The rules in pictures

| Rule | Picture |
|---|---|
| A round thing is one box | `round_shapes`: a barrel and a pumpkin as single boxes, and as stepped boxes rounding the corners |
| Small parts are planes with transparent pixels | `planes`: a brewing stand drawn on planes, and built of cubes |
| A slant is one rotated element | `rotations`: a lectern's top as one tilted board, and as a staircase |
| No element smaller than a pixel | `model_mixels`: a dragon's head, plain, and with teeth of cubes smaller than a pixel |
| A face's UV is the size of the face | `uv_ratio`: a bookshelf mapped true, and stretched; `auto_uv`: Blockbench's Auto UV button, which sizes a face's UV to the face |
| The player is bulkier than a person | `human_proportions`: a person's outline beside Steve |
| Proportion carries character | `golem_proportions`: a small golem and the iron golem |

## The block and item model format in 1.21.1

These limits bind block and item JSON models; GeckoLib's creature models are free of them, but the shape rules still hold.

- **Bounds.** Element `from` and `to` lie between −16 and 32.
- **Rotation.**
  - One axis per element, with an `angle` of −45, −22.5, 22.5 or 45.
  - `rescale: true` stretches a 45° plane back across the whole block, as the cross model of plants does.
- **Lighting flags.**
  - `shade: false` keeps a face from the game's darkening by direction (top 100 %, north and south 80 %, east and west 60 %, bottom 50 %). Use it for things that light themselves (torch) and for cross plants.
  - `ambientocclusion: false` is for thin, flat or see-through models, which would darken oddly: torches, plants, doors, ladders, rails, panes, cauldrons.
- **Tint.** `tintindex` on a face takes the tint from the block's or item's colour handler.
- **Items.**
  - `item/generated` extrudes `layer0` (and further layers) into the sprite's cubes, so a stray pixel is a stray cube in the hand.
  - `item/handheld` holds the sprite along the hand, as tools are held.
  - Flat items light from the front in the GUI (`gui_light: front`).
  - Blocks show in the inventory turned 30° down and 225° round, at 0.625 scale (`block/block`'s `display`).
