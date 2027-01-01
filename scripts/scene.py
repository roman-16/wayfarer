import subprocess
from pathlib import Path

from drive import Failure

SHEET = Path("/tmp/wayfarer-sheet.jpg")
TILE = "960x540+4+4"
LINE_TICKS = 6
QUIET_TICKS = 170
STILL = (
    "gui off",
    "/gamemode creative",
    "/gamerule doDaylightCycle false",
    "/gamerule doMobSpawning false",
    "/gamerule doWeatherCycle false",
    "/gamerule keepInventory true",
    "/weather clear",
    "/time set 3000",
)


def still(play):
    play(STILL)


def beside(play, who):
    """Puts the player beside one of the pack's people and right-clicks them."""
    person = f'@e[type=wayfarer:person] if data entity @s {{who:"{who.upper()}"}}'
    for east, south in ((1.6, 0), (-1.6, 0), (0, 1.6), (0, -1.6)):
        replies = play(
            (
                f"/execute as {person} at @s positioned ~{east} ~ ~{south} if block ~ ~ ~ #minecraft:air if block ~ ~1 ~ #minecraft:air run tp @p ~ ~ ~",
                "wait 3",
            )
        )
        if replies[0].get("chat"):
            play((f"/execute as {person} at @p anchored eyes run tp @p ~ ~ ~ facing entity @s eyes", "wait 4", "use"))
            return
    raise Failure(f"beside failed: nobody called {who.upper()} stands near, or there is no room beside them")


def chosen(answers, wanted):
    if wanted is None:
        return len(answers)
    if wanted.isdigit():
        return int(wanted)
    found = [number for number, answer in enumerate(answers, 1) if wanted in answer]
    if not found:
        raise Failure(f"talk failed: no answer holds '{wanted}' among {answers}")
    return found[0]


def talk(play, wanted):
    """Plays the talk on the screen to its end and prints it, giving the wanted answers one after the other and the last one once they run out."""
    wanted = list(wanted)
    last = None
    quiet = 0
    while quiet < QUIET_TICKS:
        seen = play((f"wait {LINE_TICKS}", "seen"))[-1].get("seen", {})
        line = seen.get("subtitle")
        if line and line != last:
            print(line)
        quiet = 0 if line != last else quiet + LINE_TICKS
        last = line
        answers = [answer for answer in seen.get("answers", "").split(" | ") if answer]
        if answers:
            number = chosen(answers, wanted.pop(0) if wanted else None)
            print(
                "\n".join(f"{'>' if each == number else ' '} {each} {answer}" for each, answer in enumerate(answers, 1))
            )
            play(("wait 12", f"answer {number}", "wait 4"))
            quiet = 0


def sheet(folder, names, columns):
    """Joins the named screenshots into one picture."""
    shots = [folder / f"{name}.png" for name in names]
    missing = [shot.name for shot in shots if not shot.exists()]
    if missing:
        raise Failure(f"sheet failed: no screenshot {', '.join(missing)} in {folder}")
    subprocess.run(
        ["magick", "montage", *map(str, shots), "-tile", f"{columns}x", "-geometry", TILE, str(SHEET)], check=True
    )
    print(SHEET)
