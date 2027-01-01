import argparse
import json
import os
import shutil
import signal
import subprocess
import sys
import time
from pathlib import Path

import drive
import hotswap
import scene
from drive import Failure, crashes, running

ROOT = Path(__file__).resolve().parent.parent
SEAT = drive.seat("client")
CLIENT = SEAT.folder
DRIVER = CLIENT / "driver"
GAME = DRIVER / "game.pid"
LAUNCHED = DRIVER / "launched.json"
SCREEN = DRIVER / "screen.pid"
SCREEN_DISPLAY = DRIVER / "screen-display"
SCREEN_LOG = DRIVER / "screen.log"
SNAPSHOT = DRIVER / "classes"
LAUNCH_LOG = CLIENT / "launch.log"
CRASHES = CLIENT / "crash-reports"
LOCK = ROOT / "build/launch.lock"
SCREEN_SIZE = (1920, 1080)
SCREEN_SECONDS = 20
START_SECONDS = 600
RUN_SECONDS = 300
STOP_SECONDS = 120
FRESH = "play"


def screen(visible):
    environment = dict(os.environ)
    if visible:
        return environment
    if shutil.which("gamescope") is None:
        raise Failure(
            "the hidden screen needs gamescope from the system (programs.gamescope.enable); run with --visible"
        )
    release_screen()
    width, height = (str(side) for side in SCREEN_SIZE)
    announce = (
        f'printf %s "$DISPLAY" > {SCREEN_DISPLAY}.tmp && mv {SCREEN_DISPLAY}.tmp {SCREEN_DISPLAY}; exec sleep infinity'
    )
    alone = {key: value for key, value in environment.items() if key not in ("DISPLAY", "WAYLAND_DISPLAY")}
    with SCREEN_LOG.open("w") as log:
        process = subprocess.Popen(
            ["gamescope", "--backend", "headless", "-W", width, "-H", height, "-w", width, "-h", height]
            + ["--", "sh", "-c", announce],
            env=alone,
            stdin=subprocess.DEVNULL,
            stdout=log,
            stderr=subprocess.STDOUT,
            start_new_session=True,
        )
    SCREEN.write_text(str(process.pid))
    deadline = time.monotonic() + SCREEN_SECONDS
    while not SCREEN_DISPLAY.exists() and process.poll() is None and time.monotonic() < deadline:
        time.sleep(drive.CHECK_SECONDS)
    if not SCREEN_DISPLAY.exists():
        release_screen()
        raise Failure("the hidden screen (gamescope) did not start; run with --visible to use the user's screen")
    environment.pop("WAYLAND_DISPLAY", None)
    return environment | {"DISPLAY": SCREEN_DISPLAY.read_text(), "XDG_SESSION_TYPE": "x11"}


def release_screen():
    if running(SCREEN):
        # gamescope segfaults and dumps core when asked to stop, so the hidden screen is killed outright.
        os.kill(int(SCREEN.read_text()), signal.SIGKILL)
        deadline = time.monotonic() + STOP_SECONDS
        while running(SCREEN) and time.monotonic() < deadline:
            time.sleep(drive.CHECK_SECONDS)
    for screen_file in (SCREEN, SCREEN_DISPLAY):
        screen_file.unlink(missing_ok=True)


def wanted(arguments):
    world = FRESH if arguments.fresh or arguments.seed else arguments.world or ""
    return {
        "mode": arguments.mode,
        "seed": arguments.seed or "",
        "visible": arguments.visible,
        "world": world,
    }


def refusal(log: Path) -> str | None:
    """The line that says which part of a mod could not be loaded, after which the game never opens."""
    lines = log.read_text(errors="replace").splitlines() if log.exists() else []
    if not any("broken mod state" in line for line in lines):
        return None
    return next(
        (line.split("]: ", 1)[-1] for line in lines if "Failed to register" in line or "ModLoadingException" in line),
        "a mod is broken",
    )


def start(arguments):
    wish = wanted(arguments)
    fresh = bool(arguments.fresh or arguments.seed)
    saves = CLIENT / "saves"
    if wish["world"] and not fresh and not (saves / wish["world"]).is_dir():
        raise Failure(f"start failed: no save {wish['world']} in {saves.relative_to(ROOT)}")
    if running(GAME) and LAUNCHED.exists() and json.loads(LAUNCHED.read_text()) == wish and not arguments.fresh:
        print(f"the client is running in {wish['world'] or 'the title screen'} ({CLIENT.relative_to(ROOT)})")
        return
    if running(GAME):
        stop(None)
    drive.room()
    DRIVER.mkdir(parents=True, exist_ok=True)
    for stale in ("ready", "failed.txt", "done.txt", "commands.txt", "quit", "game.pid", "screen.txt"):
        (DRIVER / stale).unlink(missing_ok=True)
    if fresh:
        shutil.rmtree(saves / FRESH, ignore_errors=True)
    before = crashes(CRASHES)
    started = time.monotonic()
    with drive.locked(LOCK):
        subprocess.run(
            ["python3", "scripts/instance.py", "client", str(CLIENT), "--mode", arguments.mode]
            + ([] if arguments.visible else ["--hidden"]),
            cwd=ROOT,
            check=True,
        )
        try:
            environment = screen(arguments.visible) | {
                "WAYFARER_GAME_DIRECTORY": str(CLIENT),
                "WAYFARER_SEED": wish["seed"],
                "WAYFARER_SWAP_PORT": str(hotswap.port("client_swap_port") + SEAT.offset()),
                "WAYFARER_WORLD": wish["world"],
                "LD_LIBRARY_PATH": f"{os.environ.get('DEVBOX_PACKAGES_DIR', '')}/lib:/run/opengl-driver/lib",
            }
            with LAUNCH_LOG.open("w") as log:
                launch = subprocess.Popen(
                    ["./gradlew", "--console=plain", "runPlay"],
                    cwd=ROOT / "mod",
                    env=environment,
                    stdin=subprocess.DEVNULL,
                    stdout=log,
                    stderr=subprocess.STDOUT,
                    start_new_session=True,
                )
            hotswap.remember(SNAPSHOT)
            LAUNCHED.write_text(json.dumps(wish))
            deadline = time.monotonic() + START_SECONDS
            while not (DRIVER / "ready").exists():
                if (DRIVER / "failed.txt").exists():
                    raise Failure((DRIVER / "failed.txt").read_text())
                if (broken := refusal(LAUNCH_LOG)) is not None:
                    raise Failure(f"start failed: {broken}; see {LAUNCH_LOG}")
                if crashes(CRASHES) - before:
                    raise Failure(f"start failed: the game crashed; see {sorted(crashes(CRASHES) - before)[-1]}")
                if time.monotonic() > deadline:
                    standing = DRIVER / "screen.txt"
                    shown = f", standing at {standing.read_text()}" if standing.exists() else ""
                    raise Failure(
                        f"start failed: the game did not open within {START_SECONDS} s{shown}; see {LAUNCH_LOG}"
                    )
                if GAME.exists() and not running(GAME):
                    raise Failure(f"start failed: the game exited; see {LAUNCH_LOG}")
                drive.alive(launch, LAUNCH_LOG)
                time.sleep(drive.CHECK_SECONDS)
        except Failure:
            release_screen()
            raise
    where = wish["world"] or "the title screen"
    hidden = "the user's screen" if arguments.visible else "a hidden screen"
    print(f"the client is running in {where} on {hidden} (opened in {time.monotonic() - started:.0f} s)")


def play(steps, timeout=RUN_SECONDS):
    if not running(GAME):
        raise Failure("run failed: no client runs; start one with `python3 scripts/client.py start`")
    (DRIVER / "done.txt").unlink(missing_ok=True)
    (DRIVER / "commands.txt").write_text("\n".join(steps) + "\n")
    deadline = time.monotonic() + timeout
    while not (DRIVER / "done.txt").exists():
        if not running(GAME):
            raise Failure(f"run failed: the game exited; see {LAUNCH_LOG}")
        if time.monotonic() > deadline:
            raise Failure(f"run failed: the batch did not finish within {timeout} s")
        time.sleep(drive.CHECK_SECONDS)
    return [json.loads(line) for line in (DRIVER / "done.txt").read_text().splitlines()]


def run(arguments):
    steps = arguments.steps or [line for line in sys.stdin.read().splitlines() if line.strip()]
    done = play(steps, arguments.timeout)
    print("\n".join(json.dumps(line, ensure_ascii=False) for line in done))
    if any("error" in line for line in done):
        sys.exit(1)


def talk(arguments):
    if arguments.who:
        scene.beside(play, arguments.who)
    scene.talk(play, arguments.answers)


def swap(arguments):
    if not running(GAME):
        raise Failure("swap failed: no client runs")
    print(json.dumps(hotswap.swap(hotswap.port("client_swap_port") + SEAT.offset(), SNAPSHOT)))


def stop(arguments):
    if running(GAME):
        (DRIVER / "quit").write_text("")
        deadline = time.monotonic() + STOP_SECONDS
        while running(GAME) and time.monotonic() < deadline:
            time.sleep(drive.CHECK_SECONDS)
        if running(GAME):
            os.kill(int(GAME.read_text()), signal.SIGKILL)
    release_screen()
    LAUNCHED.unlink(missing_ok=True)
    if arguments is not None:
        print("the client has stopped")


def checkpoint(arguments):
    world = json.loads(LAUNCHED.read_text())["world"] if running(GAME) and LAUNCHED.exists() else ""
    if not world:
        raise Failure("checkpoint failed: no world is open")
    play(["save"])
    target = CLIENT / "checkpoints" / arguments.name
    shutil.rmtree(target, ignore_errors=True)
    shutil.copytree(CLIENT / "saves" / world, target, ignore=shutil.ignore_patterns("session.lock"))
    print(f"checkpoint {arguments.name} keeps {world} ({target.relative_to(ROOT)})")


def restore(arguments):
    source = CLIENT / "checkpoints" / arguments.name
    if not source.exists():
        raise Failure(f"restore failed: no checkpoint {arguments.name}")
    if running(GAME):
        stop(None)
    target = CLIENT / "saves" / arguments.name
    shutil.rmtree(target, ignore_errors=True)
    shutil.copytree(source, target)
    arguments.fresh = False
    arguments.seed = None
    arguments.world = arguments.name
    start(arguments)


def main():
    parser = argparse.ArgumentParser(description="Drive the dev client: start it, run steps in it, stop it")
    commands = parser.add_subparsers(dest="command", required=True)
    start_parser = commands.add_parser("start", help="open the client in a world; returns once the world is open")
    start_parser.add_argument("--fresh", action="store_true", help="a fresh natural world, played in survival")
    start_parser.add_argument("--seed", help="a fresh natural world grown from this seed")
    start_parser.add_argument("--world", help="a save by its folder name")
    start_parser.add_argument("--mode", choices=["full", "lean", "shipped"], default="full")
    start_parser.add_argument(
        "--visible", action="store_true", help="draw on the user's screen instead of a hidden one"
    )
    run_parser = commands.add_parser("run", help="run steps in the running client, one line of JSON each")
    run_parser.add_argument("steps", nargs="*")
    run_parser.add_argument("--timeout", type=int, default=RUN_SECONDS)
    commands.add_parser("swap", help="compile and swap changed code into the running client")
    checkpoint_parser = commands.add_parser("checkpoint", help="save the open world and keep a copy of it under a name")
    checkpoint_parser.add_argument("name")
    restore_parser = commands.add_parser("restore", help="open a kept copy of a world as the save of the same name")
    restore_parser.add_argument("name")
    restore_parser.add_argument("--mode", choices=["full", "lean", "shipped"], default="full")
    restore_parser.add_argument(
        "--visible", action="store_true", help="draw on the user's screen instead of a hidden one"
    )
    sheet_parser = commands.add_parser("sheet", help=f"join screenshots into one picture, {scene.SHEET}")
    sheet_parser.add_argument("names", nargs="+", help="the names the shots were taken under")
    sheet_parser.add_argument("--columns", type=int, default=2)
    commands.add_parser("still", help="make the open world hold still for pictures: noon, no mobs, no weather, no HUD")
    commands.add_parser("stop", help="quit the client; returns once it has exited")
    talk_parser = commands.add_parser("talk", help="play the talk on the screen to its end and print it")
    talk_parser.add_argument("--with", dest="who", help="stand beside this person first and right-click them")
    talk_parser.add_argument("answers", nargs="*", help="what to answer in turn, by number or by a part of its words")
    arguments = parser.parse_args()
    try:
        {
            "checkpoint": checkpoint,
            "restore": restore,
            "run": run,
            "sheet": lambda wanted: scene.sheet(CLIENT / "screenshots", wanted.names, wanted.columns),
            "start": start,
            "still": lambda wanted: scene.still(play),
            "stop": stop,
            "swap": swap,
            "talk": talk,
        }[arguments.command](arguments)
    except Failure as failure:
        sys.exit(str(failure))


main()
