import argparse
import colorsys
import statistics
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
ARTIFACTS = ROOT / "mod/build/moddev/artifacts"
GENERATED = ROOT / "mod/src/generated/resources/assets/wayfarer/textures"
OUT = Path("/tmp/wayfarer-art")
BLOCKBENCH = (
    "https://raw.githubusercontent.com/JannisX11/blockbench.net/HEAD/static/images/wiki/guides/minecraft_style_guide/"
)
PICTURES = (
    "anti_aliasing",
    "auto_uv",
    "banding",
    "block_tiling",
    "box_uv",
    "dithering",
    "entity_creation",
    "golem_proportions",
    "hsv",
    "hue_shifting",
    "human_proportions",
    "item_creation",
    "jaggies",
    "model_mixels",
    "noisy_texture",
    "pancake_shading",
    "pillow_shading",
    "planes",
    "rotations",
    "round_shapes",
    "texture_mixels",
    "unnecessary_dithering",
    "uv_ratio",
)
SLOT_GREY = (139, 139, 139, 255)
GAP_GREY = (198, 198, 198, 255)
SHOWN_SIZE = 256
TILED_SIZE = 384
SWATCH = 16
GAP = 16
RAMP_MIN_SATURATION = 0.2
RAMP_MIN_VALUE = 0.08
RAMP_HUE_FAMILY = 25
RAMP_MIN_SHADES = 4


class Texture:
    def __init__(self, name, width, height, pixels, animated):
        self.name = name
        self.width = width
        self.height = height
        self.pixels = pixels
        self.animated = animated

    def at(self, x, y):
        return self.pixels[y * self.width + x]

    def first_frame(self):
        if not self.animated:
            return self
        return Texture(self.name, self.width, self.width, self.pixels[: self.width * self.width], False)


def fail(what, why):
    sys.exit(f"{what} failed: {why}")


def vanilla_jar():
    found = sorted(ARTIFACTS.glob("*client-extra*.jar"))
    if not found:
        fail("finding the vanilla jar", f"none in {ARTIFACTS.relative_to(ROOT)}; run `just compile`")
    return zipfile.ZipFile(found[-1])


def from_file(name, path):
    if not path.exists():
        fail(f"reading {name}", f"no {path}")
    return path.read_bytes(), Path(f"{path}.mcmeta").exists()


def source(name):
    if name.endswith(".png"):
        return from_file(name, Path(name))
    if name.startswith("wayfarer:"):
        return from_file(name, GENERATED / f"{name.removeprefix('wayfarer:')}.png")
    entry = f"assets/minecraft/textures/{name.removeprefix('minecraft:')}.png"
    with vanilla_jar() as jar:
        try:
            return jar.read(entry), f"{entry}.mcmeta" in jar.namelist()
        except KeyError:
            fail(f"reading {name}", f"the vanilla jar has no {entry}")


def decode(name):
    data, animated = source(name)
    size = subprocess.run(["magick", "identify", "-format", "%w %h", "png:-"], input=data, capture_output=True)
    if size.returncode:
        fail(f"reading {name}", size.stderr.decode().strip())
    width, height = (int(part) for part in size.stdout.split()[:2])
    raw = subprocess.run(
        ["magick", "png:-", "-depth", "8", "rgba:-"], input=data, capture_output=True, check=True
    ).stdout
    pixels = [tuple(raw[i : i + 4]) for i in range(0, len(raw), 4)]
    return Texture(name, width, height, pixels, animated)


def encode(path, width, height, pixels):
    raw = b"".join(bytes(pixel) for pixel in pixels)
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["magick", "-size", f"{width}x{height}", "-depth", "8", "rgba:-", str(path)], input=raw, check=True)


def hsv(rgb):
    hue, saturation, value = colorsys.rgb_to_hsv(*(channel / 255 for channel in rgb))
    return hue * 360, saturation, value


def brightness(rgb):
    red, green, blue = (channel / 255 for channel in rgb)
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue


def hue_distance(a, b):
    distance = abs(a - b) % 360
    return min(distance, 360 - distance)


def palette(texture):
    counts = {}
    for pixel in texture.pixels:
        if pixel[3]:
            counts[pixel[:3]] = counts.get(pixel[:3], 0) + 1
    return dict(sorted(counts.items(), key=lambda item: brightness(item[0])))


def describe(colour, count):
    hue, saturation, value = hsv(colour)
    return f"#{colour[0]:02x}{colour[1]:02x}{colour[2]:02x}  h{hue:3.0f} s{saturation * 100:3.0f} v{value * 100:3.0f}  ×{count}"


def over(pixel, backdrop):
    alpha = pixel[3] / 255
    return (*(round(p * alpha + b * (1 - alpha)) for p, b in zip(pixel[:3], backdrop[:3], strict=True)), 255)


def render(texture, tiled):
    width = texture.width * (3 if tiled else 1)
    height = texture.height * (3 if tiled else 1)
    scale = max(1, (TILED_SIZE if tiled else SHOWN_SIZE) // max(width, height))
    colours = list(palette(texture))
    columns = max(1, width * scale // SWATCH)
    swatch_rows = -(-len(colours) // columns)
    canvas_width = width * scale
    canvas_height = height * scale + GAP // 2 + swatch_rows * SWATCH
    pixels = [GAP_GREY] * (canvas_width * canvas_height)
    for y in range(height * scale):
        for x in range(width * scale):
            source_pixel = texture.at(x // scale % texture.width, y // scale % texture.height)
            pixels[y * canvas_width + x] = over(source_pixel, SLOT_GREY)
    for index, colour in enumerate(colours):
        left = index % columns * SWATCH
        top = height * scale + GAP // 2 + index // columns * SWATCH
        for y in range(top, top + SWATCH - 1):
            for x in range(left, left + SWATCH - 1):
                pixels[y * canvas_width + x] = (*colour, 255)
    return canvas_width, canvas_height, pixels


def show(names, tiled):
    textures = [decode(name) for name in names]
    rendered = [render(texture.first_frame() if tiled else texture, tiled) for texture in textures]
    width = sum(part[0] for part in rendered) + GAP * (len(rendered) - 1)
    height = max(part[1] for part in rendered)
    pixels = [GAP_GREY] * (width * height)
    left = 0
    for part_width, part_height, part in rendered:
        for y in range(part_height):
            pixels[y * width + left : y * width + left + part_width] = part[y * part_width : (y + 1) * part_width]
        left += part_width + GAP
    stem = "_".join(name.replace(":", "_").replace("/", "_").removesuffix(".png") for name in names)
    path = OUT / f"{stem}{'_tiled' if tiled else ''}.png"
    encode(path, width, height, pixels)
    for texture in textures:
        counts = palette(texture)
        print(f"{texture.name}  {texture.width}x{texture.height}  {len(counts)} colours, dark to light:")
        for colour, count in counts.items():
            print(f"  {describe(colour, count)}")
    print(path)


def ramps(counts):
    chromatic = sorted(
        (colour for colour in counts if hsv(colour)[1] >= RAMP_MIN_SATURATION and hsv(colour)[2] >= RAMP_MIN_VALUE),
        key=lambda colour: hsv(colour)[0],
    )
    families = []
    for colour in chromatic:
        for family in families:
            if hue_distance(hsv(family[0])[0], hsv(colour)[0]) <= RAMP_HUE_FAMILY:
                family.append(colour)
                break
        else:
            families.append([colour])
    return [sorted(family, key=lambda c: hsv(c)[2]) for family in families if len(family) >= RAMP_MIN_SHADES]


VANILLA = {
    "block": {
        "black": "blocks: 4 of 1012 use it",
        "colours": "blocks median 9, most 5-16",
        "partial": "blocks: only stained glass, ice, honey, water, portals",
    },
    "entity": {
        "black": "entities: 117 of 524 use it",
        "colours": "entities median 18, most 10-33",
        "partial": "entities: only slime, vex, glow layers, banners",
    },
    "item": {
        "black": "items: 5 of 553 use it",
        "colours": "items median 10, most 6-16",
        "partial": "items: none",
    },
}


def kind(name, texture, opaque):
    whole = len(opaque) == texture.width * texture.height
    if "entity/" in name:
        return "entity", "entity map"
    if "block/" in name:
        return "block", "block tile" if whole else "block with cut-outs"
    if "item/" in name or not whole:
        return "item", "item sprite"
    return "block", "block tile"


def measure(name):
    texture = decode(name).first_frame()
    counts = palette(texture)
    opaque = [(x, y) for y in range(texture.height) for x in range(texture.width) if texture.at(x, y)[3]]
    family, label = kind(name, texture, opaque)
    vanilla = VANILLA[family]
    lines = [f"{name}  {texture.width}x{texture.height}  {label}"]
    lines.append(f"  colours            {len(counts):<28} vanilla {vanilla['colours']}")
    spans = [hue_distance(hsv(ramp[0])[0], hsv(ramp[-1])[0]) for ramp in ramps(counts)]
    if spans:
        listed = ", ".join(f"{span:.0f}°" for span in spans)
        lines.append(f"  ramp hue shift     {listed:<28} vanilla median 4-5°, a quarter over 13-15°")
    black = counts.get((0, 0, 0), 0)
    lines.append(f"  pure black         {f'{black} px' if black else 'none':<28} vanilla {vanilla['black']}")
    partial = sum(1 for x, y in opaque if texture.at(x, y)[3] < 255)
    lines.append(f"  semi-transparent   {f'{partial} px' if partial else 'none':<28} vanilla {vanilla['partial']}")
    if label == "item sprite":
        lines.extend(sprite_lines(texture, opaque))
    elif label == "block tile":
        lines.extend(tile_lines(texture))
    print("\n".join(lines))


def sprite_lines(texture, opaque):
    xs = [x for x, _ in opaque]
    ys = [y for _, y in opaque]
    margin = min(min(xs), min(ys), texture.width - 1 - max(xs), texture.height - 1 - max(ys))
    silhouette = f"{max(xs) - min(xs) + 1}x{max(ys) - min(ys) + 1}, margin {margin}"
    lines = [f"  silhouette         {silhouette:<28} vanilla median 14x14, margin 0 or 1"]

    def clear(x, y):
        return not (0 <= x < texture.width and 0 <= y < texture.height) or not texture.at(x, y)[3]

    edge = {(x, y) for x, y in opaque if any(clear(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}
    inside = [point for point in opaque if point not in edge]
    if edge and inside:
        ratio = statistics.mean(brightness(texture.at(*p)[:3]) for p in edge) / max(
            statistics.mean(brightness(texture.at(*p)[:3]) for p in inside), 1e-6
        )
        lines.append(f"  outline brightness {f'{ratio:.2f} of the inside':<28} vanilla median 0.54")
    lit = [p for p in edge if clear(p[0] - 1, p[1]) or clear(p[0], p[1] - 1)]
    shaded = [p for p in edge if clear(p[0] + 1, p[1]) or clear(p[0], p[1] + 1)]
    lit_only = [p for p in lit if p not in shaded]
    shaded_only = [p for p in shaded if p not in lit]
    if lit_only and shaded_only:
        difference = statistics.mean(brightness(texture.at(*p)[:3]) for p in lit_only) - statistics.mean(
            brightness(texture.at(*p)[:3]) for p in shaded_only
        )
        verdict = "top-left lighter" if difference > 0 else "top-left NOT lighter"
        lines.append(f"  edge light         {f'{verdict} ({difference:+.2f})':<28} vanilla: top-left lighter in 94%")
    return lines


def tile_lines(texture):
    def step(a, b):
        return sum(abs(p - q) for p, q in zip(a, b, strict=True))

    width, height = texture.width, texture.height
    inner = [step(texture.at(x, y), texture.at(x + 1, y)) for y in range(height) for x in range(width - 1)]
    inner += [step(texture.at(x, y), texture.at(x, y + 1)) for y in range(height - 1) for x in range(width)]
    seams = [step(texture.at(width - 1, y), texture.at(0, y)) for y in range(height)]
    seams += [step(texture.at(x, height - 1), texture.at(x, 0)) for x in range(width)]
    values = [brightness(pixel[:3]) for pixel in texture.pixels]
    seam = statistics.mean(seams) / max(statistics.mean(inner), 1e-6)
    spread = f"spread {statistics.pstdev(values):.2f}, range {max(values) - min(values):.2f}"
    return [
        f"  seams              {f'{seam:.2f} of an inner step':<28} vanilla median 1.0; higher only where a board or brick line sits on the edge",
        f"  contrast           {spread:<28} vanilla blocks: spread 0.08, range 0.27",
    ]


def blockbench(names):
    unknown = [name for name in names if name not in PICTURES]
    if unknown:
        fail("fetching Blockbench pictures", f"no picture named {', '.join(unknown)}; known: {', '.join(PICTURES)}")
    folder = OUT / "blockbench"
    folder.mkdir(parents=True, exist_ok=True)
    for name in names or PICTURES:
        path = folder / f"{name}.png"
        if not path.exists():
            try:
                with urllib.request.urlopen(f"{BLOCKBENCH}{name}.png", timeout=60) as response:
                    path.write_bytes(response.read())
            except OSError as error:
                fail(f"fetching Blockbench picture {name}", str(error))
        print(path)


def main():
    parser = argparse.ArgumentParser(
        description="Look at textures beside vanilla's: enlarged with their palettes, measured against vanilla, "
        "and the Blockbench style guide's pictures."
    )
    commands = parser.add_subparsers(dest="command", required=True)
    shown = commands.add_parser("show", help="draw textures enlarged with their palettes into /tmp/wayfarer-art/")
    shown.add_argument("textures", nargs="+", help="item/stick (vanilla), wayfarer:item/ember, or a PNG path")
    shown.add_argument("--tile", action="store_true", help="lay each texture 3x3, as a wall")
    measured = commands.add_parser("measure", help="print a texture's numbers beside vanilla's")
    measured.add_argument("textures", nargs="+", help="item/stick (vanilla), wayfarer:item/ember, or a PNG path")
    fetched = commands.add_parser("blockbench", help="download the Blockbench style guide's pictures")
    fetched.add_argument("pictures", nargs="*", help=f"any of: {', '.join(PICTURES)}; none for all")
    arguments = parser.parse_args()
    if arguments.command == "show":
        show(arguments.textures, arguments.tile)
    elif arguments.command == "measure":
        for name in arguments.textures:
            measure(name)
    else:
        blockbench(arguments.pictures)


if __name__ == "__main__":
    main()
