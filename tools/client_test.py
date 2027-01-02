#!/usr/bin/env python3
"""Plays through the whole mod in the real game, for every jar, and takes screenshots along the way.

    python3 tools/client_test.py [--only fabric-26.4 ...] [--parts dinner book ...] [--release 0.5.0] [--keep-worlds]

It copies each branch to build/client-test, adds bridge/Bridge.java to the copy, starts ./gradlew runClient on a screen of its own,
and plays with a real player: it looks at things and presses keys. Commands only prepare a scene, and check what came of it.
--two-players has two of them join a real server with the finished jar, and hold one dinner together.
--release tests a release from releases.json rather than the branches as they are now. With --keep-worlds, the worlds that
come out of it go to build/old-worlds, for this script and test_jars.py to see if a newer version of the mod can still read them.
"""
import argparse
import concurrent.futures
import json
import os
import pathlib
import re
import shutil
import signal
import socket
import subprocess
import sys
import time
import traceback

import common
from common import MOD, before

WORK = common.ROOT / "build" / "client-test"
OLD_WORLDS = common.ROOT / "build" / "old-worlds"
NEWEST = ["26.1", "26.2", "26.3", "26.4"]
TARGETS = {f"{loader}-{mc}": (loader, mc) for mc in ["1.20.1", "1.21.1", *NEWEST] for loader in ("fabric", "neoforge")}
TARGETS["forge-1.20.1"] = ("forge", "1.20.1")
# Where two players join a real server
TOGETHER = ["fabric-1.20.1", "fabric-1.21.1", f"fabric-{NEWEST[-1]}"]

Y = -60  # The first free layer of a flat world
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"]
NEW_WOODS = {"pale_oak": "26.1", "poplar": "26.3"}
# Guests that came with a later Minecraft, a dish they like, and their gift
NEW_KIN = [("parched", "26.1", "moonmilk_chowder", r"minecraft:tipped_arrow"), ("frostbite", "26.4", "leftover_hash", r"id: ")]
# A dish that each guest likes, and the gift from the README. Neighbours at the table do not quarrel in this order.
GUESTS = [
    ("skeleton", "moonmilk_chowder", r"minecraft:tipped_arrow"),
    ("spider", "sticky_bun", rf"{MOD}:silk_wrap"),
    ("zombie", "leftover_hash", r"id: "),
    ("creeper", "blazing_chili", rf"{MOD}:contained_burp"),
    ("enderman", "chorus_compote", r"ount: 8"),
    ("phantom", "lullaby_tea", r"minecraft:glass_bottle"),
    ("witch", "swamp_gumbo", None),  # Stirs something into another dish, or leaves a potion
]
EFFECTS = {
    "leftover_hash": "nourishment", "moonmilk_chowder": "night_vision", "blazing_chili": "fire_resistance", "gunpowder_fizz": "haste",
    "sticky_bun": "speed", "chorus_compote": "jump_boost", "swamp_gumbo": "water_breathing", "lullaby_tea": "slow_falling",
    "duskbell_risotto": "regeneration", "candied_duskbells": "absorption", "mulled_duskbell": "invisibility", "midnight_platter": "nourishment",
    "nightcap": "resistance", "ember_toddy": "strength", "pumpkin_steamer": "comfort",
}
WARM_DRINKS = ["nightcap", "ember_toddy", "pumpkin_steamer"]  # Since 0.9.0
DRINKS = {"gunpowder_fizz", "lullaby_tea", "mulled_duskbell", *WARM_DRINKS}
SNACKS = {"sticky_bun", "candied_duskbells"}


def furniture(wood, kind):
    return f"{MOD}:{kind if wood == 'oak' else f'{wood}_{kind}'}"


# ---- The copy of the project ----

def sources(mc, release):
    """The project for this Minecraft version: a release, or the branch as it is checked out, or else as it is on GitHub."""
    branch = common.branch_of(mc)
    if release:
        commits = json.loads((common.ROOT / "releases.json").read_text())[release]["commits"]
        return common.export(commits[branch], WORK / "sources" / f"{release}-{branch}")
    if branch == "main":
        return common.ROOT
    trees = subprocess.run(["git", "worktree", "list", "--porcelain"], cwd=common.ROOT, capture_output=True, text=True, check=True).stdout
    for tree in trees.split("\n\n"):
        if f"branch refs/heads/{branch}" in tree:
            return pathlib.Path(tree.split("\n", 1)[0].removeprefix("worktree "))
    commit = subprocess.run(["git", "rev-parse", f"origin/{branch}"], cwd=common.ROOT, capture_output=True, text=True, check=True).stdout.strip()
    return common.export(commit, WORK / "sources" / commit)


def for_version(text, mc):
    """Uncomments the lines that are marked for this version."""
    def pick(match):
        lines = {"before": lambda version: before(mc, version), "from": lambda version: not before(mc, version)}
        words = match.group(2).split()
        return match.group(1) + (match.group(3) if all(lines[word](version) for word, version in zip(words[::2], words[1::2])) else "")
    return re.sub(r"(?m)^( *)//\[([^]]+)] (.*)$", pick, text)


def write_if_new(file, content):
    if not file.exists() or file.read_bytes() != content:
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(content)


def copy_project(source, folder, mc):
    skip = {".git", ".gradle", "build", "run", "runs", "branding", "tools"}
    wanted = {}
    for file in source.rglob("*"):
        path = file.relative_to(source)
        if file.is_file() and not skip & set(path.parts):
            wanted[path] = file.read_bytes()
    main = pathlib.Path("common/src/main/java") / MOD
    wanted[main / "bridge" / "Bridge.java"] = for_version((common.ROOT / "tools" / "bridge" / "Bridge.java").read_text(), mc).encode()
    entry = wanted[main / "HostsDelight.java"].decode()
    wanted[main / "HostsDelight.java"] = re.sub(r"(public static void register\(\) \{\n)", r"\1        hostsdelight.bridge.Bridge.start();\n", entry, count=1).encode()
    for path, content in wanted.items():
        write_if_new(folder / path, content)
    for file in list(folder.rglob("src/**/*")):
        if file.is_file() and file.relative_to(folder) not in wanted:
            file.unlink()
    (folder / "gradlew").chmod(0o755)


# ---- The game ----

class Failed(Exception):
    """Something without which a part of the test makes no sense."""


class Game:
    def __init__(self, target, project, report, shots):
        self.loader, self.mc = TARGETS[target]
        self.target, self.project, self.report, self.shots = target, project, report, shots
        self.game = "forge" if target == "neoforge-1.20.1" else self.loader
        self.run_folder = project / self.game / "run" / ("client" if before(self.mc, "26.1") else f"{self.mc}/client")
        self.log = WORK / "logs" / f"{target}.log"
        self.process = self.screen = self.socket = None

    def prepare(self):
        for name in ("saves", "config", "screenshots", "logs"):
            shutil.rmtree(self.run_folder / name, ignore_errors=True)
        self.run_folder.mkdir(parents=True, exist_ok=True)
        (self.run_folder / "options.txt").write_text("\n".join([
            "overrideWidth:1280", "overrideHeight:720", "pauseOnLostFocus:false", "onboardAccessibility:false", "tutorialStep:none", "skipMultiplayerWarning:true", "joinedFirstServer:true",
            "renderDistance:5", "simulationDistance:5", "graphicsMode:0", "maxFps:30", "guiScale:2", "soundCategory_master:0.0", "narrator:0",
            "enableVsync:false", "ao:true", "mipmapLevels:0", "bobView:false", "autoJump:false", "inactivityFpsLimit:\"minimized\""]) + "\n")

        if self.game != "fabric":
            # The loader opens the window before the game reads its options
            (self.run_folder / "config").mkdir()
            (self.run_folder / "config" / "fml.toml").write_text("earlyWindowWidth = 1280\nearlyWindowHeight = 720\n")

    def start(self, arguments=()):
        read, write = os.pipe()
        self.screen = subprocess.Popen(["Xvfb", "-displayfd", str(write), "-screen", "0", "1280x720x24", "-nolisten", "tcp"], pass_fds=[write],
                                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        os.close(write)
        with os.fdopen(read) as pipe:
            self.display = f":{pipe.readline().strip()}"
        with socket.socket() as free:
            free.bind(("127.0.0.1", 0))
            self.port = free.getsockname()[1]
        runtime = WORK / "runtime" / self.target
        shutil.rmtree(runtime, ignore_errors=True)
        runtime.mkdir(parents=True, mode=0o700)
        java = 25 if self.mc.startswith("26.") else 21
        environment = {**os.environ, "JAVA_HOME": str(common.java(java)), "DISPLAY": self.display, "HOSTSDELIGHT_BRIDGE": str(self.port), "XDG_RUNTIME_DIR": str(runtime),
                       "LIBGL_ALWAYS_SOFTWARE": "1", "GALLIUM_DRIVER": "llvmpipe", "LP_NUM_THREADS": "2", "SDL_VIDEO_FORCE_EGL": "1", "SDL_VIDEO_X11_FORCE_EGL": "1", "ALSOFT_DRIVERS": "null"}
        environment.pop("WAYLAND_DISPLAY", None)
        command = ["./gradlew", f":{self.game}:runClient", "--no-daemon", "--console=plain"]
        if self.mc.startswith("26."):
            command.append(f"-Pmc={self.mc}")
        if self.target == "neoforge-1.20.1":
            command.append("-Pneoforge")
        if self.game == "fabric" and not arguments:
            # Otherwise it is somebody else every time. The other loaders have a name of their own.
            arguments = ["--username", "Host"]
        if arguments:
            command.append("--args=" + " ".join(arguments))
        self.environment = environment
        for attempt in range(4):
            self.log.parent.mkdir(parents=True, exist_ok=True)
            self.process = subprocess.Popen(command, cwd=self.project, env=environment, stdout=open(self.log, "w"), stderr=subprocess.STDOUT, start_new_session=True)
            if self.connect(1500):
                return
            if not re.search(r"status code (429|5\d\d)|Could not (GET|HEAD)|Connection reset|timed out|Failed to download", self.log.read_text(errors="replace")):
                break
            self.report.say("a download failed, trying again in a few minutes")
            time.sleep(150)
        raise Failed(f"the game did not start, see {self.log}")

    def connect(self, seconds):
        end = time.time() + seconds
        while time.time() < end and self.process.poll() is None:
            try:
                self.socket = socket.create_connection(("127.0.0.1", self.port), timeout=240)
                self.answers = self.socket.makefile("r", encoding="utf-8")
                if "error" not in self.ask("state", check=False):
                    return True
                self.socket.close()
            except OSError:
                pass
            time.sleep(2)
        return False

    def ask(self, what, check=True, **details):
        self.socket.sendall((json.dumps({"do": what, **details}) + "\n").encode())
        line = self.answers.readline()
        if not line:
            raise Failed(f"the game stopped, see {self.log}")
        answer = json.loads(line)
        if check and "error" in answer:
            raise Failed(f"{what} {details}: {answer['error']}")
        return answer

    def stop(self):
        try:
            if self.process and self.process.poll() is None:
                self.ask("stop", check=False)
                self.process.wait(60)
        except (Failed, OSError, subprocess.TimeoutExpired):
            pass
        for process in (self.process, self.screen):
            if process and process.poll() is None:
                try:
                    os.killpg(process.pid, signal.SIGKILL) if process is self.process else process.kill()
                except ProcessLookupError:
                    pass

    # ---- Commands ----

    def run(self, *commands):
        said = []
        for command in commands:
            said += self.ask("command", command=command)["said"]
        return said

    def test(self, condition):
        return any("Test passed" in line for line in self.run(f"execute if {condition}"))

    def until(self, condition, seconds=30):
        """Waits for a function, or for an "execute if"."""
        end = time.time() + seconds
        while time.time() < end:
            if condition() if callable(condition) else self.test(condition):
                return True
            time.sleep(0.4)
        return False

    def data(self, where):
        for line in self.run(f"data get {where}"):
            if "has the following" in line:
                return line.split("data: ", 1)[-1]
        return ""

    def gamerule(self, old, new, value):
        self.run(f"gamerule {old if before(self.mc, '26.1') else new} {value}")

    def dish(self, x, z, y=Y):
        return self.data(f"block {x} {y} {z} Dish")

    def count(self, item):
        """How many of an item the player has."""
        found = re.search(r"Found (\d+)", " ".join(self.run(f"clear @s {item} 0")))
        return int(found.group(1)) if found else 0

    # ---- The player ----

    def key(self, key, seconds=0.0):
        self.ask("key", key=key, down=True)
        time.sleep(seconds)
        self.ask("key", key=key, down=False)

    def look(self, x, y, z):
        self.ask("look", x=x, y=y, z=z)
        time.sleep(0.25)

    def hold(self, item, count=1):
        """An item in the first slot of the hotbar, or nothing."""
        self.run(f"item replace entity @s hotbar.0 with {item} {count}")
        self.key("key.keyboard.1")
        time.sleep(0.3)

    def stand(self, x, z, y=Y, look=None):
        self.run(f"tp @s {x} {y} {z}")
        time.sleep(0.4)
        if look:
            self.look(*look)

    def use(self, x, y, z, height=1.0):
        """Right-clicks a block from the north."""
        self.stand(x + 0.5, z - 1.6)
        self.look(x + 0.5, y + height - 0.02, z + 0.4)
        self.key("key.mouse.right")
        time.sleep(0.4)

    def place(self, item, x, y, z, height=1.0):
        """Puts an item down on the block below, and says whether that worked."""
        for _ in range(8):
            self.hold(item)
            self.use(x, y - 1, z, height)
            if self.until(f"block {x} {y} {z} {item}", 3):
                return True
        return False

    # ---- Screens ----

    def state(self):
        return self.ask("state")

    def shot(self, name):
        self.shots.mkdir(parents=True, exist_ok=True)
        time.sleep(0.5)
        file = self.shots / f"{name}.png"
        subprocess.run(["import", "-window", "root", str(file)], env=self.environment, check=True, capture_output=True)
        return file

    def mouse(self, x, y, click=False, shift=False):
        """Moves the real mouse to a place on the screen, in the units of the screen."""
        scale = self.state().get("scale", 2)
        steps = ["mousemove", str(int(x * scale) + 3), str(int(y * scale)), "sleep", "0.1", "mousemove", str(int(x * scale)), str(int(y * scale)), "sleep", "0.15"]
        if click:
            steps += (["keydown", "shift"] if shift else []) + ["mousedown", "1", "sleep", "0.1", "mouseup", "1"] + (["keyup", "shift"] if shift else [])
        subprocess.run(["xdotool", *steps], env=self.environment, check=True)
        time.sleep(0.4)

    def press(self, text):
        self.ask("press", text=text)

    def enter_world(self, seconds=300):
        """Waits until the player is in the world, and agrees to whatever the game asks first."""
        agree = r"Yes|Proceed|I [Kk]now [Ww]hat.*|Create Backup and Load|Skip|Ignore.*|Continue|Load Anyway|Upgrade.*|Don't Backup.*|Accept.*|OK"
        end = time.time() + seconds
        while time.time() < end:
            state = self.state()
            if state["connected"] and not state["screen"]:
                time.sleep(2)
                return
            for wanted in ("I [Kk]now [Ww]hat.*", agree):
                if any(widget["active"] and re.fullmatch(wanted, widget["text"]) for widget in state.get("widgets", [])):
                    self.press(wanted)
                    break
            time.sleep(1)
        self.shot("stuck")
        raise Failed(f"could not enter the world: {self.state()}")

    def create_world(self):
        if not self.until(lambda: self.state()["screen"].endswith("TitleScreen"), 180):
            self.shot("no-title-screen")
            raise Failed(f"no title screen: {self.state()}")
        time.sleep(2)
        self.ask("create")
        if not self.until(lambda: self.state()["screen"].endswith("CreateWorldScreen"), 120):
            raise Failed(f"no screen to create a world with: {self.state()}")
        self.ask("settings", name="world")
        self.press("Create New World")
        self.enter_world()

    def leave(self):
        # Minecraft 1.21.1 never stops saving if chunks are still being made, which has nothing to do with the mod
        time.sleep(10)
        self.ask("leave")
        if not self.until(lambda: self.state()["screen"].endswith("TitleScreen") and not self.state()["connected"], 120):
            raise Failed(f"could not leave the world: {self.state()}")

    def reopen(self, name="world"):
        self.ask("open", name=name)
        self.enter_world()

    def world(self, name="world"):
        return self.run_folder / "saves" / name

    def config(self):
        return self.run_folder / "config" / f"{MOD}-common.toml"


# ---- The test ----

class Test:
    """Every part has its own corner of a flat world, and starts with a clean slate."""

    def __init__(self, game, report):
        self.game, self.report, self.check = game, report, report.check
        self.woods = [*WOODS, *(wood for wood, since in NEW_WOODS.items() if not before(game.mc, since) and self.has(f"{wood}_supper_table"))]

    @property
    def lacks_kin(self):
        """Releases before 0.7.0 did not know them."""
        return "parched" not in (self.game.project / "common/src/main/java" / MOD / "guest/GuestType.java").read_text()

    def has(self, block):
        return any((self.game.project / "common/src").rglob(f"blockstates/{block}.json"))

    @property
    def dishes(self):
        """An older release does not have all of them."""
        return {dish: effect for dish, effect in EFFECTS.items() if any((self.game.project / "common/src").rglob(f"models/item/{dish}.json"))}

    def set_up(self):
        game = self.game
        game.gamerule("doDaylightCycle", "advance_time", "false")
        game.gamerule("doWeatherCycle", "advance_weather", "false")
        game.gamerule("doMobSpawning", "spawn_mobs", "false")
        game.gamerule("keepInventory", "keep_inventory", "true")
        game.run("weather clear", "difficulty normal", "gamemode survival @s", f"spawnpoint @s 0 {Y} -20")

    def clean(self):
        """A quiet night with nobody around."""
        self.game.run(f"kill @e[type=!player]", "effect clear @s", "clear @s", "time set 18000", "gamemode survival @s",
                      "effect give @s minecraft:resistance 10000 4 true")
        self.game.run("kill @e[type=item]")

    def floor(self, x, z, size=12):
        self.game.run("ride @s dismount", f"tp @s {x} {Y} {z - 3}")
        time.sleep(1.5)
        self.game.run("kill @e[type=!player]", "kill @e[type=item]")  # Slimes that were here before the world went quiet
        self.game.run(f"fill {x - size} {Y} {z - size} {x + size} {Y + 6} {z + size} minecraft:air", f"fill {x - size} {Y - 1} {z - size} {x + size} {Y - 1} {z + size} minecraft:grass_block")

    def summon(self, kind, x, z, y=Y, extra=""):
        # Phantoms get tired of waiting, and creepers and zombies should not hurt anything while they wait.
        self.game.run(f"summon minecraft:{kind} {x} {y} {z} {{PersistenceRequired:0b,CanPickUpLoot:0b{extra}}}")

    def sits(self, kind):
        return self.game.test(f"entity @e[type=minecraft:{kind},distance=..40,limit=1]") and any("Test passed" in line for line in self.game.run(
            f"execute as @e[type=minecraft:{kind},distance=..40] on vehicle if entity @s[type={MOD}:seat]"))

    def table_for(self, x, z, dishes, wood="oak", by_hand=False):
        """Tables from x on, with a chair on the south side of each, candles at the west end, and the bell beside them."""
        game = self.game
        for i, dish in enumerate(dishes):
            if not by_hand:
                game.run(f"setblock {x + i} {Y} {z} {furniture(wood, 'supper_table')}[west={str(i > 0).lower()},east={str(i < len(dishes) - 1).lower()}]",
                         f"setblock {x + i} {Y} {z + 1} {furniture(wood, 'dining_chair')}[facing=north]")
                self.serve(x + i, z, dish)
        game.run(f"setblock {x - 2} {Y} {z} {MOD}:candelabra[lit=true]", f"setblock {x - 4} {Y} {z} {MOD}:dinner_bell")

    def serve(self, x, z, dish):
        for _ in range(8):
            self.game.hold(dish if ":" in dish else f"{MOD}:{dish}")
            self.game.use(x, Y, z)
            if self.game.until(lambda: self.game.dish(x, z), 3):
                return
        self.game.shot("not-served")
        raise Failed(f"could not serve {dish}")

    def ring(self, x, z):
        """Rings the bell until the candelabra knows who the host is."""
        for _ in range(8):
            self.game.hold("minecraft:air")
            self.game.use(x - 4, Y, z, 0.5)
            if self.game.until(lambda: self.game.data(f"block {x - 2} {Y} {z} DinnerHost"), 3):
                return
        self.game.shot("bell")
        raise Failed("the bell does not start a dinner")

    def is_lit(self, x, z):
        return self.game.test(f"block {x - 2} {Y} {z} {MOD}:candelabra[lit=true]")

    # ---- Parts ----

    def woods_part(self):
        """A laid table with chairs in every wood."""
        game, x, z = self.game, 0, 0
        self.clean()
        self.floor(x + 6, z, 14)
        for i, wood in enumerate(self.woods):
            game.run(f"setblock {x + i} {Y} {z} {furniture(wood, 'supper_table')}[west={str(i > 0).lower()},east={str(i < len(self.woods) - 1).lower()}]",
                     f"setblock {x + i} {Y} {z + 1} {furniture(wood, 'dining_chair')}[facing=north]", f"setblock {x + i} {Y} {z - 1} {furniture(wood, 'dining_chair')}[facing=south]")
        game.run("time set 6000", "gamemode creative @s")
        placed = all(game.test(f"block {x + i} {Y} {z} {furniture(wood, 'supper_table')}") for i, wood in enumerate(self.woods))
        self.check(f"tables and chairs in all {len(self.woods)} woods", placed)
        for side, start in (("left", 0), ("right", len(self.woods) // 2)):
            game.stand(x + start + 3.5, z - 5, look=(x + start + 3.5, Y + 0.3, z))
            game.shot(f"woods-{side}")
        self.clean()
        for number, wood in enumerate(self.woods):
            if number % 4 == 0 or wood in NEW_WOODS:
                ok = game.place(furniture(wood, "supper_table"), x, Y, z + 6) and game.place(furniture(wood, "dining_chair"), x, Y, z + 8)
                self.check(f"the player can put down {wood} furniture", ok)
                game.run(f"fill {x} {Y} {z + 6} {x} {Y} {z + 8} minecraft:air")

    def dinner_part(self):
        """One of every guest except the Warden, at a table that the player lays by hand."""
        game, x, z = self.game, 0, 40
        self.clean()
        self.floor(x + 2, z, 22)
        for i in range(len(GUESTS)):
            if not game.place(f"{MOD}:supper_table", x + i, Y, z):
                raise Failed("the player cannot place a table")
        for i in range(len(GUESTS)):
            # From the other side, so that it stands against the table
            game.hold(f"{MOD}:dining_chair")
            for _ in range(8):
                game.run("ride @s dismount")
                game.stand(x + i + 0.5, z + 3.2, look=(x + i + 0.5, Y - 0.02, z + 1.6))
                game.key("key.mouse.right")
                if game.until(f"block {x + i} {Y} {z + 1} {MOD}:dining_chair", 2):
                    break
        self.check("chairs turn to the table by themselves", all(game.test(f"block {x + i} {Y} {z + 1} {MOD}:dining_chair[facing=north]") for i in range(len(GUESTS))))
        self.check("the player can place the candelabra and the bell", game.place(f"{MOD}:candelabra", x - 2, Y, z) and game.place(f"{MOD}:dinner_bell", x - 4, Y, z))
        for i, (_, dish, _) in enumerate(GUESTS):
            self.serve(x + i, z, dish)
        # For the witch, who would rather season the host's supper than the plate of another guest. Nobody has a chair there.
        game.run(f"setblock {x + 2} {Y} {z - 7} {MOD}:supper_table")
        self.serve(x + 2, z - 7, "minecraft:bread")
        self.check("every dish lies on its plate", all(dish in game.dish(x + i, z) for i, (_, dish, _) in enumerate(GUESTS)))
        game.hold("minecraft:flint_and_steel")
        game.use(x - 2, Y, z, 0.6)
        self.check("flint and steel light the candles", game.until(f"block {x - 2} {Y} {z} {MOD}:candelabra[lit=true]", 5))
        for i, (kind, _, _) in enumerate(GUESTS):
            self.summon(kind, x - 4 + 2 * i, z + 14, Y + 12 if kind == "phantom" else Y)
        self.ring(x, z)
        game.run("gamemode creative @s")
        game.stand(x + 3.5, z - 4.5, look=(x + 3.5, Y + 0.8, z + 1))
        seated, given, best = set(), {}, 0
        end = time.time() + 240
        while time.time() < end and (len(given) < len(GUESTS) or len(seated) < len(GUESTS)):
            now = {kind for kind, _, _ in GUESTS if kind not in seated and self.sits(kind)}
            seated |= now
            here = len(game.run(f"execute as @e[type={MOD}:seat] run data get entity @s Pos"))
            if here > best:
                best = here
                game.shot("dinner")
            for i, (kind, dish, gift) in enumerate(GUESTS):
                plate = game.dish(x + i, z)
                if kind in seated and kind not in given and f'"{MOD}:{dish}"' not in plate and not self.sits(kind):
                    given[kind] = plate
            time.sleep(0.3)
        # Or a gift that can be eaten
        bewitched = game.until(lambda: "bewitched" in game.dish(x + 2, z - 7) or any("bewitched" in game.dish(x + i, z) for i in range(len(GUESTS))), 5)
        game.shot("dinner-gifts")
        for kind, dish, gift in GUESTS:
            self.check(f"the {kind} comes and sits down", kind in seated)
            self.check(f"the {kind} leaves its gift", kind in given and (bewitched if kind == "witch" else re.search(gift, given[kind])), given.get(kind, "nothing"))
        self.check("the arrows carry the effect of the meal", "night_vision" in given.get("skeleton", "") or "Id: 16" in given.get("skeleton", ""), given.get("skeleton"))
        self.check("nobody was hurt, and the candles still burn", self.is_lit(x, z))

    def regular_part(self):
        """The same skeleton on four nights: after the third it has a name, on the fourth a napkin and twice the gift."""
        game, x, z = self.game, 0, 80
        self.clean()
        self.floor(x, z, 30)
        self.table_for(x, z, ["moonmilk_chowder"])
        self.summon("skeleton", x + 3, z + 12)
        for night in range(1, 5):
            for attempt in range(3):
                self.ring(x, z)
                game.run("gamemode creative @s")
                game.stand(x + 0.5, z - 3.5, look=(x + 0.5, Y + 0.8, z + 1))
                if game.until(lambda: self.sits("skeleton"), 60):
                    break
                # That counts as a failure, but the other nights can still tell something.
                game.shot("regular-missing")
                self.check(f"the skeleton comes on night {night}", False, f"skeleton at {game.data('entity @e[type=minecraft:skeleton,limit=1] Pos')}, "
                           f"candles {game.data(f'block {x - 2} {Y} {z}')}, plate {game.dish(x, z)}, seats {game.data(f'entity @e[type={MOD}:seat,limit=1] Pos')}")
                game.run("gamemode survival @s", "kill @e[type=minecraft:skeleton]", f"setblock {x - 2} {Y} {z} minecraft:air", f"setblock {x - 2} {Y} {z} {MOD}:candelabra[lit=true]")
                time.sleep(2)
                if night == 1:
                    self.summon("skeleton", x + 3, z + 12)
            else:
                return
            if night == 4:
                time.sleep(1.2)
                game.shot("regular-with-napkin")
            arrows = game.until(lambda: "tipped_arrow" in game.dish(x, z), 60)
            count = int(re.search(r"ount: (\d+)", game.dish(x, z) + " ount: 0").group(1))
            self.check(f"night {night}: {8 if night < 3 else 16} arrows", arrows and count == (8 if night < 3 else 16), count)
            game.run("gamemode survival @s")
            if night < 4:
                if night == 3:
                    named = game.until("entity @e[type=minecraft:skeleton,nbt={CustomNameVisible:1b}]", 5)
                    self.check("a guest who came on three nights gets a name", named)
                    game.shot("regular-named")
                    self.check("and goes home after dinner", game.until(lambda: not game.test("entity @e[type=minecraft:skeleton]"), 60))
                # A guest is full for five minutes. One who burnt up can come again right away.
                game.run("kill @e[type=minecraft:skeleton]")
                game.run("time add 24000", f"data remove block {x} {Y} {z} Dish", f"setblock {x} {Y} {z} minecraft:air", f"setblock {x} {Y} {z} {MOD}:supper_table",
                         f"setblock {x - 2} {Y} {z} minecraft:air", f"setblock {x - 2} {Y} {z} {MOD}:candelabra[lit=true]", "kill @e[type=item]")
                self.serve(x, z, "moonmilk_chowder")
        self.regular_comes = True

    def book_part(self):
        """Every page of the Guestbook."""
        game = self.game
        self.clean()
        game.hold(f"{MOD}:guestbook")
        game.look(0, Y + 60, 0)
        game.key("key.mouse.right")
        if not self.check("the Guestbook opens", game.until(lambda: "Guestbook" in game.state()["screen"], 10)):
            return
        pages = 1
        game.shot("book-01")
        while pages < 20:
            state = game.state()
            arrows = [widget for widget in state["widgets"] if widget["active"] and widget["x"] > state["width"] / 2 and "Next" in widget["text"] + "Next" * (widget["text"] == "")
                      and widget["y"] < 190]
            if not arrows:
                break
            game.mouse(arrows[-1]["x"], arrows[-1]["y"], click=True)
            pages += 1
            game.shot(f"book-{pages:02}")
        self.check("the Guestbook has pages to turn", pages > 3, pages)
        game.ask("close")

    def achieved(self, name, criterion=None, player=None):
        """Whether the player has an advancement for hosts, or one part of it."""
        wanted = "true" if criterion is None else f"{{{criterion}=true}}"
        who = f"@a[name={player}," if player else "@s["
        return self.game.test(f"entity {who}advancements={{{MOD}:host/{name}={wanted}}}]")

    def kin_part(self):
        """The guests that not every version has eat what others of their kind eat."""
        game, x, z = self.game, 0, 470
        for kind, since, dish, gift in NEW_KIN:
            if before(game.mc, since) or self.lacks_kin:
                continue
            self.clean()
            self.floor(x, z, 18)
            self.table_for(x, z, [dish, dish])  # A regular with the same taste may come first
            self.summon(kind, x + 1, z + 10)
            self.ring(x, z)
            game.run("gamemode creative @s")
            game.stand(x + 0.5, z - 3.5, look=(x + 0.5, Y + 0.8, z + 1))
            seated = game.until(lambda: self.sits(kind), 60)
            game.shot(f"kin-{kind}")
            self.check(f"the {kind} comes and sits down", seated)
            place = next((i for i in (0, 1) if game.test(f"entity @e[type={MOD}:seat,x={x + i},y={Y},z={z + 1},dx=0,dy=1,dz=0]")
                          and any("Test passed" in line for line in game.run(f"execute as @e[type=minecraft:{kind},x={x + i},y={Y - 1},z={z + 1},dx=0,dy=2,dz=0] if entity @s"))), 0)
            left = game.until(lambda: game.dish(x + place, z) and f'"{MOD}:{dish}"' not in game.dish(x + place, z), 60)
            self.check(f"the {kind} leaves a gift", left and re.search(gift, game.dish(x + place, z)), game.dish(x + place, z))
            game.run("gamemode survival @s")

    def drinks_part(self):
        """A phantom for every warm drink, and an enderman who finds one of them on the table.
        This comes before the other dinners: guests who have been here before get the first pick, and some like these drinks too."""
        game, x, z = self.game, 0, 510
        if WARM_DRINKS[0] not in self.dishes:
            return
        self.clean()
        self.floor(x, z, 18)
        self.table_for(x, z, WARM_DRINKS)
        for i in range(len(WARM_DRINKS)):
            self.summon("phantom", x - 4 + 4 * i, z + 8, Y + 12)
        self.ring(x, z)
        game.run("gamemode creative @s")
        game.stand(x + 1.5, z - 3.5, look=(x + 1.5, Y + 0.8, z + 1))
        together = game.until(lambda: len(game.run(f"execute as @e[type={MOD}:seat] run data get entity @s Pos")) >= 2, 90)
        game.shot("drinks")
        empty = [drink for i, drink in enumerate(WARM_DRINKS) if game.until(lambda: "glass_bottle" in game.dish(x + i, z), 120)]
        self.check("phantoms come for every warm drink, and leave the bottles", together and empty == WARM_DRINKS, [game.dish(x + i, z) for i in range(len(WARM_DRINKS))])
        self.check("nobody was hurt over a drink, and the candles still burn", self.is_lit(x, z))

        self.clean()
        self.floor(x, z, 18)
        self.table_for(x, z, ["chorus_compote", "pumpkin_steamer"])
        self.summon("enderman", x + 1, z + 8)
        self.ring(x, z)
        over = game.until(lambda: not self.is_lit(x, z), 90)
        self.check("a Pumpkin Steamer insults an enderman", over and "chorus_compote" in game.dish(x, z), game.dish(x, z))

    def advancements_part(self):
        """What the parts before this one should have earned, and how it looks."""
        game = self.game
        if not (game.project / "common/src/main/java" / MOD / "guest/Milestones.java").exists():
            return
        self.clean()
        for name, why in (("first_dinner", "a guest ate"), ("first_regular", "a guest came on three nights"), ("every_guest", "every kind of guest ate, the Warden too"),
                          ("silent_feast", "the Warden heard nothing")):
            self.check(f"the advancement {name} is there after {why}", self.achieved(name))
        game.hold(f"{MOD}:dinner_bell")
        self.check("a Dinner Bell opens the tab", game.until(lambda: self.achieved("root"), 5))
        # Without the tabs of others, ours is the one that opens. In the middle of it is the first dinner.
        game.run("clear @s", *(f"advancement revoke @s from {root}" for root in ("farmersdelight:main/root", *(f"minecraft:{tab}/root" for tab in ("story", "nether", "end", "adventure", "husbandry")))))
        time.sleep(12)  # Until the messages about them are gone
        game.key("key.keyboard.l")
        if self.check("the advancements open", game.until(lambda: "Advancements" in game.state()["screen"], 10)):
            state = game.state()
            for name, (dx, dy) in {"tab": (0, 0), "regular": (28, -27), "every-guest": (28, 0), "feast": (28, 27)}.items():
                game.mouse(state["width"] / 2 + dx, state["height"] / 2 + 4 + dy)
                game.shot(f"advancements-{name}")
            game.ask("close")

    def truce_part(self):
        """Candles that go out, an insult, and a blow each end the truce."""
        game, x, z = self.game, 0, 120
        for reason in ("candles", "insult", "blow"):
            self.clean()
            self.floor(x, z, 18)
            self.table_for(x, z, ["leftover_hash", "leftover_hash"])
            self.summon("zombie", x + 1, z + 8, extra=",Health:20f")
            self.ring(x, z)
            if not game.until(lambda: self.sits("zombie"), 60):
                self.check(f"{reason}: the zombie sits down", False)
                continue
            seat = [int(float(value)) for value in re.findall(r"(-?\d+\.\d+)d", game.data(f"entity @e[type={MOD}:seat,limit=1] Pos"))]
            calm = not game.run("execute as @e[type=minecraft:zombie] on target if entity @s[type=player]").count("Test passed")
            if reason == "candles":
                game.use(x - 2, Y, z, 0.6)
            elif reason == "insult":
                other = x + 1 if seat and seat[0] == x else x
                game.run("gamemode creative @s")
                game.use(other, Y, z)  # Takes the plate off
                self.game.hold("minecraft:rotten_flesh")
                game.use(other, Y, z)
                game.run("gamemode survival @s")
            else:
                game.hold("minecraft:stick")
                game.stand(x + (seat[0] - x if seat else 0) + 0.5, z + 3.4, look=(seat[0] + 0.5, Y + 1.4, z + 1.5))
                game.key("key.mouse.left")
            over = game.until(lambda: not self.is_lit(x, z), 20)
            angry = game.until(lambda: any("Test passed" in line for line in game.run("execute as @e[type=minecraft:zombie] on target if entity @s[type=player]")), 20)
            self.check({"candles": "putting out the candles ends the truce", "insult": "an insult ends the truce", "blow": "hitting a guest ends the truce"}[reason],
                       calm and over and angry, f"calm before {calm}, over {over}, angry {angry}")

    def warden_part(self):
        """Five meals in the Deep Dark, eaten in silence."""
        game, x, z = self.game, 0, 170
        self.clean()
        self.floor(x, z, 14)
        game.run(f"fillbiome {x - 14} {Y - 4} {z - 14} {x + 14} {Y + 10} {z + 14} minecraft:deep_dark", f"fill {x - 14} {Y - 1} {z - 14} {x + 14} {Y - 1} {z + 14} minecraft:deepslate")
        dishes = ["leftover_hash", "moonmilk_chowder", "blazing_chili", "swamp_gumbo", "duskbell_risotto"]
        for i, dish in enumerate(dishes):
            game.run(f"setblock {x + i} {Y} {z} {MOD}:supper_table[west={str(i > 0).lower()},east={str(i < 4).lower()}]")
            self.serve(x + i, z, dish)
        game.run(f"setblock {x - 2} {Y} {z} {MOD}:candelabra[lit=true]", f"setblock {x - 4} {Y} {z} {MOD}:dinner_bell")
        self.ring(x, z)
        if not self.check("the Warden comes", game.until("entity @e[type=minecraft:warden]", 40)):
            return
        game.run("gamemode spectator @s")
        game.stand(x + 2.5, z - 6, Y + 1, look=(x + 2.5, Y + 1, z))
        game.run("effect clear @s", "effect give @s minecraft:night_vision 1000 0 true")
        eating = game.until(lambda: sum("hostsdelight" in game.dish(x + i, z) for i in range(5)) <= 2, 120)
        game.shot("warden")
        plates = lambda: "".join(game.dish(x + i, z) for i in range(5)) + "".join(game.run(f"execute as @e[type=item,distance=..30] run data get entity @s Item"))
        gift = game.until(lambda: "echo_shard" in plates() and "sculk_catalyst" in plates(), 120)
        self.check("the Warden eats all five meals", eating and not re.search("|".join(dishes), plates()), plates())
        self.check("the Warden leaves echo shards and a sculk catalyst", gift, plates())
        self.check("the Warden goes back into the ground", game.until(lambda: not game.test("entity @e[type=minecraft:warden]"), 60))
        game.run("gamemode survival @s")

    def eat_part(self):
        """Every dish of the mod."""
        game = self.game
        self.floor(0, 210, 8)
        for dish, effect in self.dishes.items():
            self.clean()
            game.run("effect clear @s", "effect give @s minecraft:hunger 30 250 true")
            food = lambda: int(re.search(r"\d+", game.data("entity @s foodLevel") or "20").group())
            game.until(lambda: food() < 12, 25)
            game.run("effect clear @s")
            hungry = food()
            game.stand(0.5, 210.5, look=(0.5, Y + 30, 240))
            game.hold(f"{MOD}:{dish}")
            game.ask("key", key="key.mouse.right", down=True)
            eaten = game.until(lambda: game.count(f"{MOD}:{dish}") == 0, 10)
            game.ask("key", key="key.mouse.right", down=False)
            time.sleep(0.3)
            fed = food()
            effects = game.data("entity @s ActiveEffects" if self.game.mc == "1.20.1" else "entity @s active_effects")
            left = "minecraft:glass_bottle" if dish in DRINKS else None if dish in SNACKS else "minecraft:bowl"
            ids = {"night_vision": 16, "fire_resistance": 12, "haste": 3, "speed": 1, "jump_boost": 8, "water_breathing": 13, "slow_falling": 28, "regeneration": 10, "absorption": 22, "invisibility": 14,
                   "resistance": 11, "strength": 5}
            right = effect in effects or self.game.mc == "1.20.1" and (f"Id: {ids.get(effect)}," in effects + "," or effect in ("nourishment", "comfort") and "Id: " in effects)
            self.check(f"eating {dish}", eaten and fed > hungry and right and (left is None or game.count(left) == 1),
                       f"eaten {eaten}, food {hungry} to {fed}, effects {effects}, {left}")

    def wrap_part(self):
        """Wraps meals in silk, in the player's own crafting grid."""
        game = self.game
        self.clean()
        game.run(f"item replace entity @s hotbar.0 with {MOD}:silk_wrap", *(f"item replace entity @s hotbar.{slot} with {MOD}:leftover_hash" for slot in (1, 2, 3)))
        time.sleep(0.5)
        self.inventory()
        state = game.state()
        left, top = (state["width"] - 176) / 2, (state["height"] - 166) / 2
        for slot, (gx, gy) in enumerate([(98, 18), (116, 18), (98, 36), (116, 36)]):
            game.mouse(left + 8 + 18 * slot + 8, top + 142 + 8, click=True)
            game.mouse(left + gx + 8, top + gy + 8, click=True)
        game.shot("wrapping")
        game.mouse(left + 154 + 8, top + 28 + 8, click=True)
        game.mouse(left + 8 + 8, top + 142 + 8, click=True)
        game.mouse(left + 8 + 8, top + 142 + 6)
        game.shot("wrapped")
        game.ask("close")
        time.sleep(0.5)
        inventory = game.data("entity @s Inventory")
        self.check("three meals and a silk wrap make three wrapped meals", game.count(f"{MOD}:leftover_hash") == 3 and game.count(f"{MOD}:silk_wrap") == 0
                   and re.search(r"max_stack_size|silk_wrapped", inventory), inventory)

    def inventory(self):
        self.game.key("key.keyboard.e")
        if not self.game.until(lambda: "Inventory" in self.game.state()["screen"], 10):
            raise Failed(f"the inventory did not open: {self.game.state()}")
        time.sleep(0.5)

    def arrow_part(self):
        """Shoots an arrow that a skeleton dipped in its dinner."""
        game, x, z = self.game, 0, 80
        self.clean()
        game.stand(x + 0.5, z - 3)
        arrows = game.until(lambda: "tipped_arrow" in game.dish(x, z), 15)
        if not self.check("there are arrows from the regular to shoot", arrows):
            return
        game.hold("minecraft:air")
        game.use(x, Y, z)
        self.check("the player can take a gift from the table", game.count("minecraft:tipped_arrow") == 16)
        game.run("item replace entity @s hotbar.1 with minecraft:bow", f"summon minecraft:iron_golem {x + 0.5} {Y} {z - 12} {{NoAI:1b}}")
        game.key("key.keyboard.2")
        effects = "ActiveEffects" if game.mc == "1.20.1" else "active_effects"
        hit = False
        for _ in range(4):  # Not every shot is a hit
            if not hit:
                game.stand(x + 0.5, z - 6, look=(x + 0.5, Y + 0.9, z - 12))
                game.key("key.mouse.right", 1.6)
                hit = game.until(lambda: re.search(r"night_vision|Id: 16", game.data(f"entity @e[type=minecraft:iron_golem,limit=1,sort=nearest] {effects}")), 5)
        if not hit:
            game.shot("arrow-missed")
        self.check("a dipped arrow passes the effect on", hit, f"golem {game.data('entity @e[type=minecraft:iron_golem,limit=1,sort=nearest]')}, arrows left {game.count('minecraft:tipped_arrow')}, "
                   f"arrows shot {game.run('execute as @e[type=minecraft:arrow] run data get entity @s Pos')}, holding {game.data('entity @s SelectedItem')}")

    def burp_part(self):
        game, x, z = self.game, 0, 240
        self.clean()
        self.floor(x, z, 8)
        game.run(f"fill {x - 2} {Y} {z} {x + 2} {Y + 4} {z + 4} minecraft:stone")
        game.hold(f"{MOD}:contained_burp")
        game.stand(x + 0.5, z - 2.5, look=(x + 0.5, Y + 2.5, z))
        game.key("key.mouse.right")
        gone = game.until(lambda: "27 block" in " ".join(game.run(f"execute if blocks {x - 1} {Y + 1} {z} {x + 1} {Y + 3} {z + 2} {x - 1} {Y + 1} {z - 40} all")) or
                          "27" in " ".join(game.run(f"execute if blocks {x - 1} {Y + 1} {z} {x + 1} {Y + 3} {z + 2} {x - 1} {Y + 10} {z} all")), 10)
        self.check("a Contained Burp clears a 3x3x3 hole", gone and game.test(f"block {x - 2} {Y + 1} {z} minecraft:stone"))
        self.check("and is used up", game.count(f"{MOD}:contained_burp") == 0)

    def duskbell_part(self):
        game, x, z = self.game, 0, 270
        self.clean()
        self.floor(x, z, 8)
        game.run("time set 6000", f"fill {x - 4} {Y - 1} {z} {x + 4} {Y - 1} {z + 4} minecraft:farmland", f"fill {x - 4} {Y} {z} {x + 4} {Y} {z + 4} {MOD}:duskbells[age=5]")
        time.sleep(5)
        game.stand(x + 0.5, z - 2.5, look=(x + 0.5, Y, z + 2))
        game.shot("duskbells-day")
        self.check("duskbells stay closed by day", game.test(f"block {x} {Y} {z} {MOD}:duskbells[open=false]"))
        game.run("time set 18000")
        opened = game.until(f"block {x} {Y} {z} {MOD}:duskbells[open=true]", 20)
        time.sleep(4)
        game.shot("duskbells-night")
        self.check("duskbells open at night", opened)
        game.hold("minecraft:air")
        game.stand(x + 0.5, z - 1.5, look=(x + 0.5, Y + 0.5, z + 0.5))
        game.key("key.mouse.right")
        self.check("picking them leaves the plant", game.until(f"block {x} {Y} {z} {MOD}:duskbells[age=2]", 5))
        game.stand(x + 0.5, z)
        self.check("the player gets the flowers", game.until(lambda: game.count(f"{MOD}:duskbell") in (1, 2), 10), game.count(f"{MOD}:duskbell"))

    def hopper_part(self):
        """A dinner that hoppers serve and clear, with a lamp that says when there is a gift."""
        game, x, z = self.game, 0, 510
        if "hasGift" not in (game.project / "common/src/main/java" / MOD / "block/SupperTableBlockEntity.java").read_text():
            return  # Before 0.8.0
        self.clean()
        self.floor(x, z, 18)
        side, below = f"{x + 1} {Y} {z}", f"{x} {Y - 1} {z}"
        game.run(f"setblock {x} {Y} {z} {MOD}:supper_table", f"setblock {x} {Y} {z + 1} {MOD}:dining_chair[facing=north]", f"setblock {x - 2} {Y} {z} {MOD}:candelabra[lit=true]",
                 f"setblock {x - 4} {Y} {z} {MOD}:dinner_bell", f"setblock {side} minecraft:hopper[facing=west]", f"setblock {below} minecraft:hopper[facing=down]")
        # Through the screen of the hopper, like a player does
        game.hold(f"{MOD}:moonmilk_chowder", 3)
        game.use(x + 1, Y, z, 0.9)
        if not game.until(lambda: "HopperScreen" in game.state()["screen"], 10):
            raise Failed(f"the hopper did not open: {game.state()}")
        state = game.state()
        game.mouse((state["width"] - 176) / 2 + 16, (state["height"] - 133) / 2 + 109 + 8, click=True, shift=True)
        game.ask("close")
        self.check("a hopper serves a dish", game.until(lambda: "moonmilk_chowder" in game.dish(x, z), 15), game.dish(x, z))
        self.summon("skeleton", x + 1, z + 8)
        self.ring(x, z)
        game.run("gamemode creative @s")
        game.stand(x + 0.5, z - 3.5, look=(x + 0.5, Y + 0.3, z + 1))
        self.check("a guest sits down to it", game.until(lambda: self.sits("skeleton"), 60))
        time.sleep(1)
        game.shot("hoppers")
        arrows = lambda: game.data(f"block {below} Items")
        # A regular leaves 16, so wait until all of them are off the plate
        chowder = f'"{MOD}:moonmilk_chowder"'  # The arrows have its name in theirs
        cleared = game.until(lambda: re.search(r"ount: (8|16)b?\b", arrows()) and "tipped_arrow" not in game.dish(x, z), 60)
        self.check("the hopper below takes the whole gift", cleared and "tipped_arrow" in arrows(), f"{arrows()}, and on the plate {game.dish(x, z)}")
        self.check("the next dish is served, and the hopper below leaves it alone", game.until(lambda: chowder in game.dish(x, z), 15) and chowder not in arrows(), f"{game.dish(x, z)}, and below {arrows()}")
        game.run("gamemode survival @s")

    def reload_part(self):
        """Leaves the world in the middle of a dinner, and comes back."""
        game, x, z = self.game, 0, 310
        self.clean()
        self.floor(x, z, 18)
        self.table_for(x, z, ["moonmilk_chowder", "blazing_chili"])
        self.summon("skeleton", x + 1, z + 8)
        self.ring(x, z)
        if not self.check("the skeleton sits down", game.until(lambda: self.sits("skeleton"), 60)):
            return
        game.leave()
        game.reopen()
        self.check("the guest is still there", self.sits("skeleton") or "tipped_arrow" in game.dish(x, z))
        self.check("after coming back, the dinner goes on", game.until(lambda: "tipped_arrow" in game.dish(x, z), 60), game.dish(x, z))
        self.check("and the truce still holds", self.is_lit(x, z))

    def config_part(self):
        """Changes a setting while playing."""
        game, x, z = self.game, 0, 350
        self.clean()
        self.floor(x, z, 6)
        game.run(f"setblock {x} {Y} {z} {MOD}:candelabra[lit=true]")
        before_change = game.config().read_text()
        time.sleep(1.5)

        def save(text):
            # In one go, and never empty: the loaders are watching, and fill in whatever they miss
            with open(game.config(), "r+b") as file:
                file.write(text.ljust(len(before_change)).encode())

        save(re.sub(r"candleSeconds\s*=\s*\d+", "candleSeconds = 30", before_change))
        self.check("a setting that changes while playing counts right away", game.until(f"block {x} {Y} {z} {MOD}:candelabra[lit=false]", 60))
        time.sleep(1.5)
        save(before_change)
        time.sleep(3)

    def items_part(self):
        """Every item in the hand and in the creative tab, and the tooltips."""
        game = self.game
        self.clean()
        names = json.loads((game.project / "common/src/main/resources/assets" / MOD / "lang/en_us.json").read_text())
        assets = [game.project / "common/src" / part / "resources/assets" / MOD for part in os.listdir(game.project / "common/src")
                  if not (part.startswith("from_") and before(game.mc, part[5:]) or part.startswith("before_") and not before(game.mc, part[7:]))]
        found = [match.group(1) for key in names if (match := re.fullmatch(rf"(?:item|block)\.{MOD}\.([a-z_]+)", key))
                 and any((folder / kind / f"{match.group(1)}.json").exists() for folder in assets for kind in ("models/item", "items"))]
        self.floor(0, 390, 8)
        game.run("time set 6000", "gamemode creative @s")
        game.stand(0.5, 390.5, look=(0.5, Y + 3, 420))
        crops, unknown = [], []
        for name in dict.fromkeys(found):
            game.hold(f"{MOD}:{name}")
            time.sleep(0.5)
            if game.count(f"{MOD}:{name}") != 1:
                unknown.append(name)
            file = game.shot(f"hand-{name}")
            crops.append((name, file))
        sheet = [argument for name, file in crops for argument in ("-label", name, str(file) + "[480x440+800+280]")]
        subprocess.run(["montage", *sheet, "-tile", "8x", "-geometry", "240x220+2+2", str(game.shots / "items-in-hand.png")], check=True, capture_output=True)
        for _, file in crops:
            file.unlink()
        self.check(f"all {len(crops)} items can be held", crops and not unknown, unknown)

        game.key("key.keyboard.e")
        game.until(lambda: "CreativeModeInventoryScreen" in game.state()["screen"], 10)
        state = game.state()
        left, top = (state["width"] - 195) / 2, (state["height"] - 136) / 2
        game.shot("creative-first")
        self.creative_tabs(left, top)
        game.ask("close")
        self.clean()
        dishes = [*self.dishes][:9]
        others = [*[*self.dishes][9:], "contained_burp", "silk_wrap", "guestbook", "duskbell_seeds", "duskbell"]
        game.run(*(f"item replace entity @s hotbar.{slot} with {MOD}:{dish}" for slot, dish in enumerate(dishes)),
                 *(f"item replace entity @s inventory.{slot} with {MOD}:{item}" for slot, item in enumerate(others)))
        time.sleep(0.5)
        self.inventory()
        state = game.state()
        left, top = (state["width"] - 176) / 2, (state["height"] - 166) / 2
        for y, row in ((150, dishes), (92, others[:9]), (110, others[9:])):
            for slot, item in enumerate(row):
                game.mouse(left + 16 + 18 * slot, top + y)
                game.shot(f"tooltip-{item}")
        game.ask("close")
        self.sheet("tooltips", "tooltip-*.png", "700x420+340+180", 4)

    def sheet(self, name, files, crop, columns):
        """Puts screenshots together in one picture."""
        found = sorted(self.game.shots.glob(files))
        subprocess.run(["montage", *(f"{file}[{crop}]" for file in found), "-tile", f"{columns}x", "-geometry", "+2+2", str(self.game.shots / f"{name}.png")], check=True, capture_output=True)
        for file in found:
            file.unlink()

    def creative_tabs(self, left, top):
        """The tabs of mods are on later pages, in an order that depends on the loader. This shows all of them."""
        game = self.game
        for page in range(2, 5):
            arrows = [widget for widget in game.state()["widgets"] if widget["active"] and widget["x"] > left + 160 and abs(widget["y"] - top) < 60]
            if arrows:
                game.mouse(max(widget["x"] for widget in arrows), arrows[0]["y"], click=True)
            else:
                game.mouse(left + 185, top + 11, click=True)
            for column in range(3):
                game.mouse(left + 13 + 27 * column, top - 16, click=True)
                game.shot(f"creative-{page}-{column}")
        self.sheet("creative-tabs", "creative-?-?.png", "560x420+400+150", 3)

    # ---- Worlds from earlier versions ----

    def keep_world(self):
        """Fills a table and a chest with everything that guests have done to food, and puts the world aside."""
        game, x, z = self.game, 0, 430
        # Made by the mod itself: the arrows by a skeleton, the bewitched dish by a witch, and the wrapped one in the player's own hands.
        plates, stacks = [], self.real_things()
        self.clean()
        self.floor(x, z, 14)
        game.run("clear @s")
        wood_blocks = [(f"the {wood} {kind.replace('_', ' ')}", f"{x + 2 * i} {Y} {z + row}", furniture(wood, kind)) for i, wood in enumerate(WOODS) for row, kind in ((4, "supper_table"), (6, "dining_chair"))]
        others = [("the candelabra", f"{x} {Y} {z + 8}", f"{MOD}:candelabra[lit=false,candles=true]"), ("the dinner bell", f"{x + 2} {Y} {z + 8}", f"{MOD}:dinner_bell"),
                  ("the wild duskbells", f"{x + 4} {Y} {z + 8}", f"{MOD}:wild_duskbells")]
        for _, place, block in wood_blocks + others:
            game.run(f"setblock {place} {block}")
        for i, (what, tag, words) in enumerate(stacks):
            place = f"{x + 2 * i} {Y} {z}"
            game.run(f"setblock {place} {MOD}:supper_table", f"data merge block {place} {{Dish:{tag}}}")
            plates.append((what, place, words))
        chest = f"{x} {Y} {z - 4}"
        slots = ",".join(f"{{Slot:{i}b,{tag[1:]}" for i, (_, tag, _) in enumerate(stacks))
        game.run(f"setblock {chest} minecraft:chest", f"data merge block {chest} {{Items:[{slots}]}}")
        ready = all(all(re.search(word, game.data(f"block {place} Dish")) for word in words) for _, place, words in plates)
        self.check("the world to keep has everything in it", ready, [game.data(f"block {place} Dish") for _, place, _ in plates])
        # Something that differs from what the settings are by themselves
        config = game.config().read_text()
        for key, value in {"truceRadius": 9, "inviteRange": 50, "maxGuests": 7, "candleSeconds": 280, "patienceSeconds": 70, "quarrelChance": 0.25, "visitsToBecomeRegular": 4}.items():
            config = re.sub(rf"(?m)^(\s*{key}\s*=\s*)\S+", rf"\g<1>{value}", config)
        game.run(f"tp @s {x} {Y} {z - 8}")
        game.leave()
        target = OLD_WORLDS / game.target
        shutil.rmtree(target, ignore_errors=True)
        shutil.copytree(game.world(), target / "world")
        (target / f"{MOD}-common.toml").write_text(config)
        names = [guest["regular"]["name"] for book in common.read_books(target / "world").values() for guest in book["guests"] if "regular" in guest]
        self.check("the world to keep has a regular", names)
        (target / "kept.json").write_text(json.dumps({"blocks": [(what, place, block) for what, place, block in wood_blocks + others], "plates": plates,
                                                      "chests": [(what, chest, words) for what, _, words in stacks], "regulars": names, "witchcraft": self.effect}, indent=1))

    def real_things(self):
        """What guests really made, as text for a command, and what has to be left of it later."""
        game = self.game
        self.clean()
        self.wrap_part()
        wrapped = re.sub(r"(, )?Slot: \d+b(, )?", lambda match: ", " if match.group(1) and match.group(2) else "", game.data("entity @s Inventory[0]"))
        x, z = 0, 40
        self.clean()
        self.floor(x, z, 18)
        self.table_for(x, z, ["swamp_gumbo", "leftover_hash"])
        self.summon("witch", x, z + 8)
        self.ring(x, z)
        game.until(lambda: "bewitched" in game.dish(x + 1, z).lower(), 90)
        bewitched = game.dish(x + 1, z)
        for _ in range(3):
            self.clean()
            self.floor(x, z, 18)
            self.table_for(x, z, ["moonmilk_chowder"])
            self.summon("skeleton", x, z + 8)
            self.ring(x, z)
            if game.until(lambda: "tipped_arrow" in game.dish(x, z), 60):
                break
        self.effect = (re.findall(r'"minecraft:\w+"', re.sub(r'"minecraft:(food|item_name|lore|consumable|max_stack_size|use_remainder|apply_effects)"', "", bewitched)) or [r"Id: \d+"])[-1]
        arrows = game.dish(x, z)
        return [("a wrapped meal", wrapped, ["leftover_hash", r"ount: 3", r"max_stack_size|silk_wrapped"]),
                ("a bewitched dish", bewitched, ["leftover_hash", "bewitched_dish", self.effect]),
                ("dipped arrows", arrows, ["tipped_arrow", rf"ount: {16 if 'ount: 16' in arrows else 8}b?\b", r"night_vision|Id: 16"])]

    def old_worlds_part(self):
        """Opens the worlds of the last release, from this and from earlier versions of Minecraft, and has the regular over again."""
        game = self.game
        loader = game.loader
        names = [game.target, *(f"{'forge' if loader == 'neoforge' and mc == '1.20.1' else loader}-{mc}" for mc in ("1.21.1", "1.20.1") if before(mc, game.mc))]
        game.leave()
        for name in names:
            source = OLD_WORLDS / name
            if not self.check(f"there is a world of {name} to open", source.is_dir(), "make it with --release and --keep-worlds"):
                continue
            shutil.copytree(source / "world", game.world(f"old-{name}"), dirs_exist_ok=True)
            kept = json.loads((source / "kept.json").read_text())
            game.reopen(f"old-{name}")
            self.set_up()
            game.run("clear @s", "effect give @s minecraft:resistance 10000 4 true")
            for what, place, words in kept["plates"]:
                if name.endswith("1.20.1") and game.mc != "1.20.1":
                    words = [word for word in words if word != kept.get("witchcraft")]  # That does not come along
                x, _, z = map(int, place.split())
                game.run(f"tp @s {x} {Y} {z - 2}")
                game.until(lambda: game.data(f"block {place} Dish"), 10)
                dish = game.data(f"block {place} Dish")
                self.check(f"world of {name}: {what} is still on its plate", all(re.search(word if before(game.mc, "1.21.1") else word.replace("|silk_wrapped", ""), dish) for word in words), dish)
            game.stand(3, 427, look=(3, Y, 431))
            game.shot(f"old-{name}")
            game.hold(f"{MOD}:guestbook")
            game.look(0, Y + 60, 0)
            game.key("key.mouse.right")
            game.until(lambda: "Guestbook" in game.state()["screen"], 10)
            game.shot(f"old-{name}-book")
            self.check(f"world of {name}: opening the Guestbook gives the advancements for what is in it",
                       self.achieved("first_dinner") and self.achieved("first_regular") and self.achieved("every_guest", "skeleton"))
            self.check(f"world of {name}: but only for that", not self.achieved("silent_feast"))
            game.ask("close")
            x, z = 0, 80
            self.clean()
            game.run("time add 240000")
            self.floor(x, z, 30)
            self.table_for(x, z, ["moonmilk_chowder"])
            self.ring(x, z)
            named = game.until(lambda: any(f'"{regular}"' in game.data("entity @e[type=minecraft:skeleton,limit=1] CustomName") or regular in game.data("entity @e[type=minecraft:skeleton,limit=1] CustomName")
                                           for regular in kept["regulars"]), 60)
            self.check(f"world of {name}: the regular comes back when the bell rings", named)
            self.check(f"world of {name}: and brings twice as much", game.until(lambda: "tipped_arrow" in game.dish(x, z) and re.search("ount: 16", game.dish(x, z)), 60), game.dish(x, z))
            game.leave()
        game.reopen()

    PARTS = ["woods", "drinks", "dinner", "regular", "book", "truce", "warden", "kin", "advancements", "eat", "wrap", "arrow", "burp", "duskbell", "hopper", "reload", "config", "items", "old_worlds"]


# ---- Two players on one server ----

class Guest(Game):
    """A player on a server. Commands go through the console of that server."""

    def __init__(self, name, server, *details):
        super().__init__(*details)
        self.name, self.server = name, server
        self.log = self.log.with_name(f"{self.target}-{name}.log")

    def run(self, *commands):
        return self.server.run(*(f"execute as {self.name} at @s run {command}" for command in commands))


def play_together(target, options):
    """Ann and Bob, with the finished jar on a real server: both serve food at one dinner, and Ann rings the bell."""
    import test_jars
    report = common.Report(f"{target} for two")
    loader, mc = TARGETS[target]
    on_server = max((name for name, (its_loader, version, _, _) in test_jars.TARGETS.items() if its_loader == loader and version.startswith(mc)), key=len)
    folder = WORK / "servers" / target
    players, server = [], None
    try:
        jar, = [jar for jar in options.jars.resolve().glob("*.jar") if re.fullmatch(rf"hosts-delight-{re.escape(test_jars.TARGETS[on_server][3])}-\d+\.\d+\.\d+\.jar", jar.name)]
        shutil.rmtree(folder, ignore_errors=True)
        folder.mkdir(parents=True)
        command, version = test_jars.install(on_server, folder)
        report.say(f"{loader} {version} with {', '.join(test_jars.mods(on_server, jar, folder / 'mods'))}")
        (folder / "eula.txt").write_text("eula=true\n")
        port = 25700 + list(TARGETS).index(target)
        (folder / "server.properties").write_text(f"online-mode=false\nserver-port={port}\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nspawn-protection=0\n"
                                                  "view-distance=5\nsimulation-distance=5\ndifficulty=normal\nenforce-secure-profile=false\nwhite-list=false\nenforce-whitelist=false\nmax-tick-time=-1\n")
        (WORK / "logs").mkdir(parents=True, exist_ok=True)
        server = test_jars.Server(command, folder, WORK / "logs" / f"{target}-server.log")
        server.run(f"gamerule {'doMobSpawning' if before(mc, '26.1') else 'spawn_mobs'} false", "kill @e[type=!player]")  # Ann has to wait a while for Bob
        for name in ("Ann", "Bob"):
            project = WORK / "together" / f"{target}-{name}"
            copy_project(sources(mc, options.release), project, mc)
            player = Guest(name, server, target, project, report, WORK / "screenshots" / "together" / target)
            players.append(player)
            player.prepare()
            player.start(["--username", name, "--quickPlayMultiplayer", f"127.0.0.1:{port}"])
            player.enter_world()
        ann, bob = players
        test = Test(ann, report)
        test.set_up()
        x, z = 0, 0
        test.floor(x, z, 18)
        test.clean()
        for player in players:
            player.run("clear @s", "gamemode survival @s", "effect give @s minecraft:resistance 10000 4 true")
            report.check(f"{player.name} is on the server", server.test(f"entity {player.name}"))
        for i in range(2):
            ann.run(f"setblock {x + i} {Y} {z} {MOD}:supper_table[west={str(i > 0).lower()},east={str(i < 1).lower()}]", f"setblock {x + i} {Y} {z + 1} {MOD}:dining_chair[facing=north]")
        test.serve(x, z, "leftover_hash")
        Test(bob, report).serve(x + 1, z, "moonmilk_chowder")
        report.check("both can put a plate on the same table", "leftover_hash" in ann.dish(x, z) and "moonmilk_chowder" in ann.dish(x + 1, z))
        ann.run(f"setblock {x - 2} {Y} {z} {MOD}:candelabra[lit=true]", f"setblock {x - 4} {Y} {z} {MOD}:dinner_bell")
        test.summon("zombie", x, z + 10)
        test.summon("skeleton", x + 3, z + 10)
        test.ring(x, z)
        ann.stand(x - 0.5, z - 3, look=(x + 1, Y + 0.9, z + 1))
        bob.stand(x + 2.5, z - 3, look=(x + 1, Y + 0.9, z + 1))
        seated = ann.until(lambda: test.sits("zombie") and test.sits("skeleton"), 60)
        report.check("a guest sits down at both plates", seated)
        for player in players:
            player.shot(f"{player.name}-dinner")
        hunted = False
        end = time.time() + 60
        while time.time() < end and not ("tipped_arrow" in ann.dish(x + 1, z) and "leftover_hash" not in ann.dish(x, z)):
            hunted |= any("Test passed" in line for line in server.run("execute as @e[type=!player,type=!item] on target if entity @s[type=player]"))
            time.sleep(0.5)
        report.check("both plates are emptied, and hold a gift", "tipped_arrow" in ann.dish(x + 1, z) and '"hostsdelight:leftover_hash"' not in ann.dish(x, z), ann.dish(x, z) + ann.dish(x + 1, z))
        report.check("nobody goes after either player", not hunted and server.test(f"block {x - 2} {Y} {z} {MOD}:candelabra[lit=true]"))
        report.check("Ann, who rang the bell, has the advancement for a first dinner", test.achieved("first_dinner", player="Ann"))
        report.check("and Bob does not", not test.achieved("first_dinner", player="Bob"))
        for player in players:
            player.shot(f"{player.name}-gifts")
            player.hold(f"{MOD}:guestbook")
            player.look(0, Y + 60, 0)
            player.key("key.mouse.right")
            report.check(f"{player.name} can read the Guestbook", player.until(lambda: "Guestbook" in player.state()["screen"], 10))
            player.shot(f"{player.name}-book")
            player.ask("close")
        ids = {player.name: [int(number) for number in re.findall(r"-?\d+", player.data("entity @s UUID").replace("I;", ""))] for player in players}
        server.run("save-all flush")
        time.sleep(3)
        server.stop()
        books = {key.replace("-", ""): book for key, book in common.read_books(folder / "world").items()}
        text = {name: "".join(f"{number & 0xffffffff:08x}" for number in numbers) for name, numbers in ids.items()}
        report.check("the guests go into Ann's book, who rang the bell", len(books.get(text["Ann"], {}).get("guests", [])) == 2, books)
        report.check("and not into Bob's", not books.get(text["Bob"], {}).get("guests"), books)
        problems = [line for line in server.lines if test_jars.Test.is_problem(line)]
        report.check("the log of the server has no problems with the mod", not problems, "\n    ".join(problems[:10]))
    except Exception as problem:
        traceback.print_exc()
        report.check("the test runs to the end", False, problem)
    finally:
        for player in players:
            player.stop()
        if server:
            server.kill()
    return report


def play(target, options):
    report = common.Report(target)
    loader, mc = TARGETS[target]
    project = WORK / ("release" if options.release else "now") / target
    shots = WORK / "screenshots" / (options.release or "now") / target
    shutil.rmtree(shots, ignore_errors=True)
    started = time.time()
    game = None
    try:
        copy_project(sources(mc, options.release), project, mc)
        game = Game(target, project, report, shots)
        game.prepare()
        game.start()
        report.say(f"started after {time.time() - started:.0f} seconds")
        game.create_world()
        test = Test(game, report)
        test.set_up()
        for part in options.parts:
            try:
                getattr(test, f"{part}_part")()
            except Failed as problem:
                game.shot(f"failed-{part}")
                report.check(f"{part}", False, problem)
                if game.process.poll() is not None:
                    raise
        if options.keep_worlds:
            test.keep_world()
        # The folder that the project is in has the name of the mod too
        log = (game.run_folder / "logs" / "latest.log").read_text(errors="replace").replace(str(common.ROOT), "")
        problems = [line for line in log.splitlines() if re.search(r"Couldn't load tag|Couldn't parse|Parsing error loading|Missing (texture|model)|Unable to (load|bake|resolve).*hostsdelight", line)
                    or re.search(r"\b(WARN|ERROR|FATAL)\b.*hosts_?-?delight", line, re.I) and not re.search(r"hostsdelight-common\.toml|refmap|Configuration file|Missing data pack mod:", line)]
        report.check("the log has no problems with the mod", not problems, "\n    ".join(problems[:10]))
    except Exception as problem:
        traceback.print_exc()
        report.check("the test runs to the end", False, problem)
    finally:
        if game:
            game.stop()
    report.say(f"done after {(time.time() - started) / 60:.0f} minutes")
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--only", nargs="+", choices=TARGETS, default=list(TARGETS), metavar="TARGET", help=" ".join(TARGETS))
    parser.add_argument("--parts", nargs="+", choices=Test.PARTS, help="only some parts: %(choices)s")
    parser.add_argument("--release", help="a version from releases.json, instead of the branches as they are now")
    parser.add_argument("--keep-worlds", action="store_true", help="put the worlds in build/old-worlds")
    parser.add_argument("--two-players", action="store_true", help="two players on a real server with the finished jar, which needs --accept-eula")
    parser.add_argument("--jars", type=pathlib.Path, default=common.ROOT / "build" / "release", help="where the finished jars are, for --two-players")
    parser.add_argument("--accept-eula", action="store_true", help="say that you accept https://aka.ms/MinecraftEULA")
    parser.add_argument("--parallel", type=int, default=2)
    options = parser.parse_args()
    if options.two_players and not options.accept_eula:
        parser.error("the servers only start if you accept the Minecraft EULA, with --accept-eula")
    if options.parts is None:
        # There is nothing older than the release itself.
        options.parts = [part for part in Test.PARTS if not (options.release and part == "old_worlds")]
    if options.two_players:
        # That is a server and two games at the same time, so one after the other.
        reports = [play_together(target, options) for target in (options.only if options.only != list(TARGETS) else TOGETHER)]
    else:
        with concurrent.futures.ThreadPoolExecutor(options.parallel) as pool:
            reports = list(pool.map(lambda target: play(target, options), options.only))
    print()
    for report in reports:
        print(f"{report.name}: {report.passed} ok, {len(report.failed)} FAILED" + "".join(f"\n    {what}" for what in report.failed))
    sys.exit(any(report.failed for report in reports))


if __name__ == "__main__":
    main()
