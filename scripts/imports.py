import re
import subprocess
import zipfile
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = ROOT / "mod/src/main/java"
DEV = ROOT / "mod/src/dev/java"
JDK = [
    "java.io.IOException",
    "java.io.UncheckedIOException",
    "java.util.ArrayDeque",
    "java.util.ArrayList",
    "java.util.Arrays",
    "java.util.Collections",
    "java.util.Comparator",
    "java.util.Deque",
    "java.util.EnumMap",
    "java.util.EnumSet",
    "java.util.HashMap",
    "java.util.HashSet",
    "java.util.LinkedHashMap",
    "java.util.LinkedHashSet",
    "java.util.List",
    "java.util.Locale",
    "java.util.Map",
    "java.util.Objects",
    "java.util.Optional",
    "java.util.Set",
    "java.util.TreeMap",
    "java.util.UUID",
    "java.util.concurrent.CompletableFuture",
    "java.util.concurrent.atomic.AtomicBoolean",
    "java.util.concurrent.atomic.AtomicInteger",
    "java.util.function.BiConsumer",
    "java.util.function.BooleanSupplier",
    "java.util.function.Consumer",
    "java.util.function.Function",
    "java.util.function.Predicate",
    "java.util.function.Supplier",
    "java.util.stream.Collectors",
    "java.util.stream.IntStream",
    "java.util.stream.Stream",
    "com.mojang.logging.LogUtils",
    "com.mojang.serialization.Codec",
    "com.mojang.serialization.MapCodec",
    "io.netty.buffer.ByteBuf",
    "net.neoforged.api.distmarker.Dist",
    "net.neoforged.bus.api.EventPriority",
    "net.neoforged.bus.api.ICancellableEvent",
    "net.neoforged.bus.api.SubscribeEvent",
    "net.neoforged.fml.common.EventBusSubscriber",
    "org.slf4j.Logger",
]
INHERITED = {"Properties"}
TYPE = re.compile(r"\b(?:class|interface|enum|record)\s+(\w+)")
USED = re.compile(r"(?<![.\w])([A-Z]\w*)\b")
IMPORT = re.compile(r"^import (static )?([\w.]+);$", re.MULTILINE)


def name(qualified):
    return qualified.rsplit(".", 1)[-1]


def types():
    found = defaultdict(list)
    for jar in (ROOT / "mod/build/moddev/artifacts").glob("neoforge-*-sources.jar"):
        with zipfile.ZipFile(jar) as archive:
            for entry in archive.namelist():
                if entry.endswith(".java") and "-info" not in entry:
                    qualified = entry.removesuffix(".java").replace("/", ".")
                    found[name(qualified)].append(qualified)
    for root in (MAIN, DEV):
        for file in root.rglob("*.java"):
            outer = ".".join(file.relative_to(root).with_suffix("").parts)
            found[file.stem].append(outer)
            for inner in TYPE.findall(file.read_text())[1:]:
                found[inner].append(f"{outer}.{inner}")
    for qualified in JDK:
        found[name(qualified)] = [qualified]
    return found


def choose(offers, uses):
    """The type a bare name means: the one the code imports most, or the only one there is."""
    most = max(offers, key=lambda offer: uses[offer], default=None)
    return most if most and (uses[most] or len(offers) == 1) else None


def tidy(file, known, uses):
    text = file.read_text()
    package = re.search(r"^package ([\w.]+);", text, re.MULTILINE).group(1)
    written = IMPORT.findall(text)
    body = re.sub(r"^(?:import|package) .*$\n?", "", text, flags=re.MULTILINE).lstrip("\n")
    code = re.sub(r'"(?:\\.|[^"\\])*"', '""', body)
    beside = {other.stem for root in (MAIN, DEV) for other in (root / package.replace(".", "/")).glob("*.java")}
    settled = {name(qualified) for _, qualified in written} | set(TYPE.findall(code)) | beside | INHERITED
    wanted = {(bool(static), qualified) for static, qualified in written if re.search(rf"\b{name(qualified)}\b", body)}
    for used in sorted(set(USED.findall(code)) - settled):
        offer = choose(known.get(used, []), uses)
        if offer and offer.rsplit(".", 1)[0] != package:
            wanted.add((False, offer))
    statics = sorted(f"import static {qualified};" for static, qualified in wanted if static)
    plain = [f"import {qualified};" for qualified in sorted(qualified for static, qualified in wanted if not static)]
    blocks = [f"package {package};", "\n".join(statics), "\n".join(plain), body]
    after = "\n\n".join(block for block in blocks if block)
    if after != text:
        file.write_text(after)
        print(f"imports {file.relative_to(ROOT)}")


def main():
    listed = subprocess.run(
        ["git", "ls-files", "--modified", "--others", "--exclude-standard", "--", "mod/src/*.java"],
        cwd=ROOT,
        capture_output=True,
        text=True,
        check=True,
    ).stdout.split()
    known = types()
    uses = Counter(
        qualified
        for root in (MAIN, DEV)
        for file in root.rglob("*.java")
        for _, qualified in IMPORT.findall(file.read_text())
    )
    for path in listed:
        if (ROOT / path).exists():
            tidy(ROOT / path, known, uses)


main()
