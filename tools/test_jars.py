#!/usr/bin/env python3
"""Tests the finished jars on real servers, with what players have: the newest loader, Fabric API and Farmer's Delight.

    python3 tools/test_jars.py --accept-eula [--only fabric-26.4 ...] [--jars FOLDER] [--worlds FOLDER]

FOLDER holds the jars of all branches, by default build/release. --worlds holds worlds from the last release, as made by
"client_test.py --keep-worlds": without them, that part is skipped and the test fails. Everything else goes to build/test-jars.
"""
import argparse
import concurrent.futures
import copy
import json
import pathlib
import queue
import re
import shutil
import subprocess
import sys
import threading
import time
import traceback
import zipfile

import common
from common import MOD, Tag, before, plain

WORK = common.ROOT / "build" / "test-jars"
CACHE = WORK / "downloads"
OPTIONS = {"truceRadius": "7", "inviteRange": "40", "maxGuests": "5", "candleSeconds": "30", "patienceSeconds": "45", "quarrelChance": "0.5", "visitsToBecomeRegular": "4"}
DEFAULTS = {"truceRadius": "8", "inviteRange": "48", "maxGuests": "8", "candleSeconds": "300", "patienceSeconds": "60", "quarrelChance": "0.35", "visitsToBecomeRegular": "3"}

# Every jar, on the oldest and the newest version of the game it is for: loader, Minecraft, Java, and the end of the name of the jar.
TARGETS = {
    "fabric-1.20.1": ("fabric", "1.20.1", 17, "fabric-1.20.1"),
    "forge-1.20.1": ("forge", "1.20.1", 17, "forge-1.20.1"),
    "neoforge-1.20.1": ("neoforge", "1.20.1", 17, "forge-1.20.1"),
    "fabric-1.21.1": ("fabric", "1.21.1", 21, "fabric-1.21.1"),
    "neoforge-1.21.1": ("neoforge", "1.21.1", 21, "neoforge-1.21.1"),
    "fabric-26.1": ("fabric", "26.1", 25, "fabric-26.1.x"),
    "fabric-26.1.2": ("fabric", "26.1.2", 25, "fabric-26.1.x"),
    "neoforge-26.1.2": ("neoforge", "26.1.2", 25, "neoforge-26.1.2"),
    "fabric-26.2": ("fabric", "26.2", 25, "fabric-26.2"),
    "neoforge-26.2": ("neoforge", "26.2", 25, "neoforge-26.2"),
    "fabric-26.3": ("fabric", "26.3", 25, "fabric-26.3"),
    "neoforge-26.3": ("neoforge", "26.3", 25, "neoforge-26.3"),
    "fabric-26.4": ("fabric", "26.4", 25, "fabric-26.4.x"),
    "fabric-26.4.1": ("fabric", "26.4.1", 25, "fabric-26.4.x"),
    "neoforge-26.4.1": ("neoforge", "26.4.1", 25, "neoforge-26.4.1"),
}


# ---- Installing ----

def newest_neoforge(mc):
    versions = common.fetch_json("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")["versions"]
    prefix = mc.split(".", 1)[1] if mc.startswith("1.") else mc if mc.count(".") == 2 else mc + ".0"
    return max((version for version in versions if version.startswith(prefix + ".")), key=lambda version: int(re.split(r"[.-]", version[len(prefix) + 1:])[0]))


def install(target, folder):
    """Puts the newest server in the folder. Returns the command that starts it."""
    loader, mc, java_version, _ = TARGETS[target]
    java = str(common.java(java_version) / "bin" / "java")
    memory = ["-Xmx1800M", "-Dterminal.jline=false", "-Dterminal.ansi=false"]
    if loader == "fabric":
        newest = common.fetch_json(f"https://meta.fabricmc.net/v2/versions/loader/{mc}")[0]["loader"]["version"]
        installer = common.fetch_json("https://meta.fabricmc.net/v2/versions/installer")[0]["version"]
        jar = common.download(f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{newest}/{installer}/server/jar", CACHE, f"fabric-server-{mc}-{newest}.jar")
        shutil.copy(jar, folder / "server.jar")
        return [java, *memory, "-jar", "server.jar", "nogui"], newest
    if loader == "forge":
        newest = common.fetch_json("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")["promos"][f"{mc}-latest"]
        url = f"https://maven.minecraftforge.net/net/minecraftforge/forge/{mc}-{newest}/forge-{mc}-{newest}-installer.jar"
    elif mc == "1.20.1":
        newest = "47.1.106"
        url = f"https://maven.neoforged.net/releases/net/neoforged/forge/{mc}-{newest}/forge-{mc}-{newest}-installer.jar"
    else:
        newest = newest_neoforge(mc)
        url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{newest}/neoforge-{newest}-installer.jar"
    installer = common.download(url, CACHE)
    for attempt in range(4):
        done = subprocess.run([java, "-jar", str(installer), "--installServer"], cwd=folder, capture_output=True, text=True)
        if done.returncode == 0:
            break
        time.sleep(60)
    else:
        raise RuntimeError(f"Could not install {loader} {newest}: {done.stdout[-2000:]}")
    arguments = next(folder.glob("libraries/net/*/*/*/unix_args.txt"))
    return [java, *memory, f"@{arguments.relative_to(folder)}", "nogui"], newest


def mods(target, jar, folder):
    loader, mc, _, _ = TARGETS[target]
    folder.mkdir(exist_ok=True)
    needed = [jar]
    if loader == "fabric":
        needed += [common.from_modrinth("fabric-api", mc, loader, CACHE), common.from_modrinth("farmers-delight-refabricated", mc, loader, CACHE)]
    elif mc.startswith("26."):
        needed.append(common.unofficial_farmers_delight(mc, CACHE))
    else:
        needed.append(common.from_modrinth("farmers-delight", mc, loader, CACHE))
    if before(mc, "26.1"):
        # Crops only grow near a player on these versions, and Carpet has players made of nothing.
        needed.append(common.from_modrinth("carpet" if loader == "fabric" else "neoforge-carpet", mc, "forge" if target == "neoforge-1.20.1" else loader, CACHE))
    for file in needed:
        shutil.copy(file, folder)
    return [file.name for file in needed]


# ---- A running server ----

class Server:
    def __init__(self, command, folder, log):
        self.folder, self.lines, self.log = folder, [], log
        self.news = queue.Queue()
        self.process = subprocess.Popen(command, cwd=folder, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace", bufsize=1)
        threading.Thread(target=self._listen, daemon=True).start()
        self.wait_for(r"Done \(", 600)

    def _listen(self):
        with open(self.log, "w") as log:
            for line in self.process.stdout:
                log.write(line)
                log.flush()
                self.lines.append(line.rstrip())
                self.news.put(line.rstrip())
        self.news.put(None)

    def wait_for(self, pattern, seconds):
        end = time.time() + seconds
        while time.time() < end:
            try:
                line = self.news.get(timeout=max(0.1, end - time.time()))
            except queue.Empty:
                break
            if line is None:
                raise RuntimeError(f"The server stopped, see {self.log}")
            if re.search(pattern, line):
                return line
        raise RuntimeError(f"The server never said {pattern}, see {self.log}")

    def run(self, *commands):
        """Runs commands, and returns everything the server said about them."""
        said = []
        for start in range(0, len(commands), 50):
            mark = f"mark{time.time_ns()}"
            for command in [*commands[start:start + 50], f"say {mark}"]:
                self.process.stdin.write(command + "\n")
            self.process.stdin.flush()
            end = time.time() + 120
            while True:
                line = self.news.get(timeout=max(0.1, end - time.time()))
                if line is None:
                    raise RuntimeError(f"The server stopped, see {self.log}")
                if mark in line:
                    break
                said.append(line)
        return said

    def test(self, condition):
        """Whether an "execute if" holds."""
        return any("Test passed" in line for line in self.run(f"execute if {condition}"))

    def until(self, condition, seconds):
        end = time.time() + seconds
        while time.time() < end:
            if self.test(condition):
                return True
            time.sleep(0.5)
        return False

    def data(self, where):
        """What "data get" says, as text, or nothing if there is nothing."""
        for line in self.run(f"data get {where}"):
            if "has the following" in line:
                return line.split("data: ", 1)[-1] if "data: " in line else line.rsplit("contents: ", 1)[-1]
        return ""

    def stop(self):
        try:
            self.process.stdin.write("stop\n")
            self.process.stdin.flush()
            self.process.wait(180)
        except (subprocess.TimeoutExpired, BrokenPipeError, ValueError):
            self.process.kill()
            raise RuntimeError(f"The server did not stop by itself, see {self.log}")

    def kill(self):
        if self.process.poll() is None:
            self.process.kill()


# ---- The checks ----

class Test:
    """Everything stands on a stone floor high in the air, in chunks around 0 0 that always stay loaded."""
    FLOOR = 150
    CORRECTED = r"hostsdelight-common\.toml"  # What the loaders say when they complete or correct the settings

    def __init__(self, target, jar, worlds, report):
        self.target, self.jar, self.worlds, self.report = target, jar, worlds, report
        self.loader, self.mc, _, _ = TARGETS[target]
        self.folder = WORK / target
        self.wood = []
        self.blocks = common.data_from(jar, rf"assets/{MOD}/blockstates/(.+)\.json")
        names = json.loads(zipfile.ZipFile(jar).read(f"assets/{MOD}/lang/en_us.json"))
        items = {match.group(1) for key in names if (match := re.fullmatch(rf"item\.{MOD}\.([a-z_]+)", key))}
        self.items = sorted((items | {match.group(1) for key in names if (match := re.fullmatch(rf"block\.{MOD}\.([a-z_]+)", key))})
                            & set(common.data_from(jar, rf"assets/{MOD}/models/item/(.+)\.json") + common.data_from(jar, rf"assets/{MOD}/items/(.+)\.json")))
        self.tables = [block for block in self.blocks if block.endswith("supper_table")]
        self.places = {block: (2 * (i % 14) - 14, self.FLOOR + 1, 2 * (i // 14) - 14) for i, block in enumerate(self.blocks)}

    def gamerule(self, old, new, value):
        return f"gamerule {old if before(self.mc, '26.1') else new} {value}"

    def config(self):
        return self.folder / "config" / f"{MOD}-common.toml"

    def write_config(self, options):
        self.config().parent.mkdir(exist_ok=True)
        self.config().write_text("".join(f"{key} = {value}\n" for key, value in options.items()))

    def read_config(self):
        return dict(re.findall(r"^\s*(\w+)\s*=\s*(\S+)", self.config().read_text(), re.M))

    def start(self, name):
        self.server = Server(self.command, self.folder, WORK / "logs" / f"{self.target}-{name}.log")
        self.server.run(self.gamerule("doDaylightCycle", "advance_time", "false"), self.gamerule("doMobSpawning", "spawn_mobs", "false"),
                        self.gamerule("doWeatherCycle", "advance_weather", "false"), "weather clear", "forceload add -16 -16 15 15")
        return self.server

    def finish(self, expected=None):
        self.server.stop()
        problems = [line for line in self.server.lines if self.is_problem(line) and not (expected and re.search(expected, line))]
        self.report.check("the log has no problems with the mod", not problems, "\n    ".join(problems[:10]))

    @staticmethod
    def is_problem(line):
        """Errors and warnings about the mod, and any tag that did not load."""
        line = line.replace(str(common.ROOT), "")  # That folder has the name of the mod too
        if re.search(r"Couldn't load tag|Couldn't parse (data|element|loot|recipe)|Parsing error loading", line):
            return True
        return bool(re.search(r"\b(WARN|ERROR|FATAL)\b", line) and re.search(r"hosts_?-?delight", line, re.I) and "Mixin" not in line.split("]:")[0])

    def run(self):
        shutil.rmtree(self.folder, ignore_errors=True)
        self.folder.mkdir(parents=True)
        (WORK / "logs").mkdir(exist_ok=True)
        self.command, version = install(self.target, self.folder)
        names = mods(self.target, self.jar, self.folder / "mods")
        self.report.say(f"{self.loader} {version} with {', '.join(names)}")
        (self.folder / "eula.txt").write_text("eula=true\n")
        port = 25600 + list(TARGETS).index(self.target)
        (self.folder / "server.properties").write_text(
            f"online-mode=false\nserver-port={port}\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nspawn-protection=0\nview-distance=5\n"
            "simulation-distance=5\nmax-tick-time=-1\nsync-chunk-writes=false\npause-when-empty-seconds=-1\ndifficulty=normal\n")
        try:
            self.new_world()
            self.same_world_again()
            self.old_world()
        finally:
            if hasattr(self, "server"):
                self.server.kill()

    # ---- A new world ----

    def new_world(self):
        self.write_config({**DEFAULTS, "candleSeconds": "30"})
        server, check, y = self.start("new"), self.report.check, self.FLOOR
        self.spawn_gardener()
        server.run(f"fill -16 {y - 1} -16 15 {y} 15 minecraft:stone", f"fill -16 {y + 1} -16 15 {y + 3} 15 minecraft:air")

        for block, (x, py, z) in self.places.items():
            crop = "duskbells" in block
            server.run(*([f"setblock {x} {y} {z} minecraft:{'grass_block' if 'wild' in block else 'farmland[moisture=7]'}"] if crop else []), f"setblock {x} {py} {z} {MOD}:{block}")
        for table in self.tables:
            server.run(f"data merge block {self.at(table)} {{Dish:{self.stack('leftover_hash')}}}")
        for i in range(0, len(self.items), 27):
            place = f"{i // 27 * 2 - 14} {y + 1} 12"
            server.run(f"setblock {place} minecraft:chest", *(f"item replace block {place} container.{slot} with {MOD}:{item}" for slot, item in enumerate(self.items[i:i + 27])))
        self.everything_is_there()
        self.duskbells()
        self.gifts()
        self.hoppers()
        self.cooking()

        server.run(f"setblock 14 {y + 1} 14 {MOD}:candelabra[lit=true]")
        lit = server.test(f"block 14 {y + 1} 14 {MOD}:candelabra[lit=true]")
        check("a changed setting works: candles that burn for 30 seconds go out", lit and server.until(f"block 14 {y + 1} 14 {MOD}:candelabra[lit=false,candles=false]", 120))
        self.finish(expected=self.CORRECTED)

    def at(self, block):
        return " ".join(map(str, self.places[block]))

    def stack(self, item):
        return f'{{id:"{MOD}:{item}",' + ("Count:1b}" if self.mc == "1.20.1" else "count:1}")

    def everything_is_there(self):
        server, check = self.server, self.report.check
        missing = [block for block in self.blocks if not server.test(f"block {self.at(block)} {MOD}:{block}")]
        check(f"all {len(self.blocks)} blocks stay where they are placed", self.blocks and not missing, missing)
        empty = [table for table in self.tables if "leftover_hash" not in server.data(f"block {self.at(table)} Dish")]
        check(f"all {len(self.tables)} tables keep their plate", self.tables and not empty, empty)
        chests = "".join(server.data(f"block {i // 27 * 2 - 14} {self.FLOOR + 1} 12 Items") for i in range(0, len(self.items), 27))
        gone = [item for item in self.items if f'"{MOD}:{item}"' not in chests]
        check(f"all {len(self.items)} items lie in a chest", self.items and not gone, gone)

    def spawn_gardener(self):
        """Before 26, crops only grow near a player."""
        if before(self.mc, "26.1"):
            self.server.run("player Gardener spawn at 0 160 0 facing 0 0 in minecraft:overworld in creative")
            self.server.until("entity @a[name=Gardener]", 30)

    def duskbells(self):
        server, y = self.server, self.FLOOR
        rows = {"sky": -4, "roof": 0}
        beds = [f"{x} {{y}} {z}" for z in rows.values() for x in range(2, 14, 2)]

        def sow():
            for bed in beds:
                server.run(f"setblock {bed.format(y=y)} minecraft:farmland[moisture=7]", f"setblock {bed.format(y=y + 1)} {MOD}:duskbells[age=0]")

        def grown(z):
            return sum(server.test(f"block {x} {y + 1} {z} {MOD}:duskbells") and not server.test(f"block {x} {y + 1} {z} {MOD}:duskbells[age=0]") for x in range(2, 14, 2))

        def rooted():
            return sum(server.test(f"block {bed.format(y=y + 1)} {MOD}:duskbells") and server.test(f"block {bed.format(y=y)} minecraft:farmland") for bed in beds)

        server.run(f"fill 1 {y + 6} -1 14 {y + 6} 1 minecraft:stone", f"fill 1 {y + 1} -8 14 {y + 5} 1 minecraft:air",
                   f"setblock 8 {y + 1} -2 minecraft:sea_lantern")
        fast, usual = self.gamerule("randomTickSpeed", "random_tick_speed", 200), self.gamerule("randomTickSpeed", "random_tick_speed", 3)
        sow()
        server.run("time set 6000", fast)
        time.sleep(20)
        self.report.check("duskbells keep dry farmland from turning to dirt", rooted() == len(beds), f"{rooted()} of {len(beds)} left")
        self.report.check("duskbells do not grow by day", grown(rows["sky"]) + grown(rows["roof"]) == 0)
        server.run(usual)
        sow()
        server.run("time set 18000", fast)
        end = time.time() + 120
        while grown(rows["sky"]) < 6 and time.time() < end:
            time.sleep(1)
        self.report.check("duskbells grow at night under the open sky", grown(rows["sky"]) == 6, f"{grown(rows['sky'])} of 6 grew")
        self.report.check("duskbells do not grow under a roof", grown(rows["roof"]) == 0)
        server.run(usual, "time set 6000")

    def gifts(self):
        for guest in ("zombie", "warden"):
            place = f"-14 {self.FLOOR + 1} 14"
            self.server.run(f"setblock {place} minecraft:air", f"setblock {place} minecraft:chest", *[f"loot insert {place} loot {MOD}:gifts/{guest}"] * 5)
            items = self.server.data(f"block {place} Items")
            self.report.check(f"the {guest} has gifts to give", "id:" in items, items)
            if guest == "warden":
                self.report.check("among them echo shards and a sculk catalyst", "echo_shard" in items and "sculk_catalyst" in items, items)

    def hoppers(self):
        """One hopper beside a table, and one under it. What lies on a second table is a gift too, and has to be one after a restart."""
        server, check, y = self.server, self.report.check, self.FLOOR + 1
        table, side, below, comparator, other = f"-8 {y} 6", f"-9 {y} 6", f"-8 {y - 1} 6", f"-8 {y} 7", f"-4 {y} 6"
        server.run(f"setblock {table} {MOD}:supper_table", f"setblock {comparator} minecraft:comparator[facing=north]", f"setblock {below} minecraft:hopper[facing=down]",
                   f"setblock {side} minecraft:hopper[facing=east]", f"item replace block {side} container.0 with minecraft:stone",
                   f"item replace block {side} container.1 with {MOD}:moonmilk_chowder 2")
        served = server.until(f'block {table} {MOD}:supper_table{{Dish:{{id:"{MOD}:moonmilk_chowder"}}}}', 30)
        time.sleep(3)  # Long enough for the hopper below to take it, if it could
        check("a hopper serves one dish, and leaves what is no food", served and re.search(r"ount: 1b?\b", server.data(f"block {table} Dish")) and "stone" in server.data(f"block {side} Items")
              and "moonmilk_chowder" in server.data(f"block {side} Items"), server.data(f"block {table}"))
        check("no hopper takes a dish", not server.data(f"block {below} Items").strip("[]"), server.data(f"block {below} Items"))
        check("a comparator sees the dish", server.data(f"block {comparator} OutputSignal") == "7", server.data(f"block {comparator} OutputSignal"))
        gift = '{id:"minecraft:arrow",' + ("Count:8b}" if self.mc == "1.20.1" else "count:8}")
        server.run(f"setblock {other} {MOD}:supper_table", f"data merge block {other} {{Dish:{gift},Gift:1b}}", f"data merge block {table} {{Dish:{gift},Gift:1b}}")
        taken = server.until(f'block {table} {MOD}:supper_table{{Dish:{{id:"{MOD}:moonmilk_chowder"}}}}', 60)
        check("a hopper takes a gift, and then the next dish is served", taken and re.search(r"ount: 8b?\b", server.data(f"block {below} Items")), server.data(f"block {below} Items"))

    def cooking(self):
        """A Cooking Pot for each of these dishes, filled by hoppers: the ingredients from above, and the bottle from the side.
        They are served in a bottle, a bowl or nothing, and one is not from this mod. Hoppers put two of the same in one slot, so none of these needs that."""
        server, y = self.server, self.FLOOR + 1
        dishes = {f"{MOD}:nightcap": [f"{MOD}:duskbell", "minecraft:cocoa_beans", "minecraft:honey_bottle"],
                  f"{MOD}:ember_toddy": ["minecraft:blaze_powder", "minecraft:sweet_berries", "minecraft:honey_bottle"],
                  f"{MOD}:pumpkin_steamer": ["farmersdelight:pumpkin_slice", "farmersdelight:milk_bottle", "minecraft:sugar"],
                  f"{MOD}:leftover_hash": ["minecraft:cooked_beef", "minecraft:potato", "farmersdelight:onion", "minecraft:bread"],
                  f"{MOD}:sticky_bun": ["farmersdelight:wheat_dough", "minecraft:honey_bottle", "minecraft:sugar"],
                  "farmersdelight:beef_stew": ["minecraft:beef", "minecraft:carrot", "minecraft:potato"]}
        places = {dish: (4 + 4 * (i % 3), 8 + 2 * (i // 3)) for i, dish in enumerate(dishes)}
        for dish, (x, z) in places.items():
            server.run(f"fill {x - 1} {y} {z} {x + 1} {y + 2} {z} minecraft:air", f"setblock {x} {y} {z} minecraft:campfire[lit=true]", f"setblock {x} {y + 1} {z} farmersdelight:cooking_pot",
                       f"setblock {x} {y + 2} {z} minecraft:hopper[facing=down]", f"setblock {x - 1} {y + 1} {z} minecraft:hopper[facing=east]",
                       *(f"item replace block {x} {y + 2} {z} container.{slot} with {item}" for slot, item in enumerate(dishes[dish])),
                       f"item replace block {x - 1} {y + 1} {z} container.0 with minecraft:{'bowl' if dish.endswith(('hash', 'stew')) else 'glass_bottle'}")
        for dish, (x, z) in places.items():
            end = time.time() + 90
            while f'"{dish}"' not in server.data(f"block {x} {y + 1} {z}") and time.time() < end:
                time.sleep(1)
            pot = server.data(f"block {x} {y + 1} {z}")
            self.report.check(f"the Cooking Pot makes {dish}", f'"{dish}"' in pot, pot)

    # ---- The same world, with mistakes in the config file ----

    def same_world_again(self):
        self.write_config({**OPTIONS, "maxGuests": '"lots"', "inviteRange": "5000"})
        self.start("again")
        self.everything_is_there()
        gift = self.server.data(f"block -4 {self.FLOOR + 1} 6")
        self.report.check("a gift on a table is still a gift", "arrow" in gift and "Gift: 1b" in gift, gift)
        self.finish(expected=self.CORRECTED)
        now = self.read_config()
        self.report.check("mistakes in the config file are corrected, and the rest stays", now == {**OPTIONS, "maxGuests": "8", "inviteRange": now["inviteRange"]}
                          and now["inviteRange"] in ("96", "48"), now)

    # ---- A world of the last release ----

    def old_worlds(self):
        """The worlds that players of this jar can come with: from this version of the game, or from an earlier one."""
        loader = "forge" if self.target == "neoforge-1.20.1" else self.loader
        same = [f"{loader}-{self.mc}"] + [f"{loader}-{self.mc.rsplit('.', 1)[0]}"] * (self.mc.count(".") == 2 and self.mc.startswith("26."))
        earlier = {"1.20.1": [], "1.21.1": ["1.20.1"]}.get(self.mc, ["1.21.1", "1.20.1"])
        found = [next((name for name in same if (self.worlds / name).is_dir()), None)] if self.worlds else [None]
        for mc in earlier:
            older = "forge" if mc == "1.20.1" and loader == "neoforge" else loader
            found.append(f"{older}-{mc}" if self.worlds and (self.worlds / f"{older}-{mc}").is_dir() else None)
        return found

    def old_world(self):
        for name in self.old_worlds():
            if name is None:
                self.report.check("there is a world from the last release to test with", False, "make them with client_test.py --keep-worlds")
                continue
            self.upgrade(self.worlds / name, name)

    def upgrade(self, source, name):
        """The world of client_test.py has a table of every wood with the things listed in kept.json, and a Guestbook."""
        check, world = self.report.check, self.folder / "world"
        kept = json.loads((source / "kept.json").read_text())
        shutil.rmtree(world)
        shutil.copytree(source / "world", world)
        shutil.copy(source / f"{MOD}-common.toml", self.config())
        options = self.read_config()
        file = common.guestbooks_file(world)
        book = read = common.read_nbt(file)
        # A guest with a name tag, who dies in an accident. That makes the game read the book, change it, and save all of it again.
        for host in book["data"]["books"].values():
            for guest in host["guests"].value:
                guest["settled"] = Tag(1, 1)
        victims = [(plain(guest)["id"], plain(guest)["type"]) for host in book["data"]["books"].values() for guest in host["guests"].value]
        common.write_nbt(file, book)
        expected = copy.deepcopy(plain(read)["data"]["books"])

        server = self.start(f"from-{name}")
        xs, zs = zip(*((int(place.split()[0]), int(place.split()[2])) for _, place, _ in kept["blocks"] + kept["plates"] + kept["chests"]))
        server.run(f"forceload add {min(xs)} {min(zs)} {max(xs)} {max(zs)}", "forceload add -16 16 31 63")  # And where the last guests were
        for what, place, test in kept["blocks"]:
            check(f"from {name}: {what}", server.until(f"block {place} {test}", 20), server.data(f"block {place}"))
        # Only 1.20.1 has notes on a wrapped meal
        new = lambda word: word if self.mc == "1.20.1" else word.replace("|silk_wrapped", "")
        if name.endswith("1.20.1") and self.mc != "1.20.1":
            for _, _, words in kept["plates"] + kept["chests"]:
                words[:] = [word for word in words if word != kept.get("witchcraft")]  # That does not come along
        for what, place, words in kept["plates"]:
            dish = server.data(f"block {place} Dish")
            check(f"from {name}: {what} is still on its plate", all(re.search(new(word), dish) for word in words), dish)
        for what, place, words in kept["chests"]:
            items = server.data(f"block {place} Items")
            check(f"from {name}: {what} is still in the chest", all(re.search(new(word), items) for word in words), items)
        end = time.time() + 60
        for uuid, kind in victims:
            digits = "".join(f"{number & 0xffffffff:08x}" for number in uuid)
            kill = "kill " + "-".join((digits[:8], digits[8:12], digits[12:16], digits[16:20], digits[20:]))
            # If it was still around in that world, or dying, that one has to go first
            while not any("Summoned" in line for line in server.run(f'summon {kind} 0 200 0 {{UUID:[I;{",".join(map(str, uuid))}],NoAI:1b,PersistenceRequired:1b}}')) and time.time() < end:
                server.run(kill)
                time.sleep(1)
            server.run(kill)
        time.sleep(2)
        # A world from Forge names a data pack for every mod, and NeoForge has one for all of them
        self.finish(expected=self.CORRECTED + "|Missing data pack mod:")
        now = common.read_books(world)
        for host in expected.values():
            for guest in host["guests"]:
                guest["settled"] = 0
                if "Size" in guest["looks"] and not before(self.mc, "26.1"):
                    guest["looks"]["size"] = guest["looks"].pop("Size")  # What the game calls the size of a phantom since then
        check(f"from {name}: the Guestbook keeps every page, guest, name and napkin", now == expected and any("regular" in guest for host in now.values() for guest in host["guests"]),
              f"\n    was {expected}\n    now {now}")
        check(f"from {name}: the settings keep their values", self.read_config() == options and options != DEFAULTS, self.read_config())


# ---- Starting ----

def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", help="say that you accept https://aka.ms/MinecraftEULA")
    parser.add_argument("--only", nargs="+", choices=TARGETS, default=list(TARGETS), metavar="TARGET", help=" ".join(TARGETS))
    parser.add_argument("--jars", type=pathlib.Path, default=common.ROOT / "build" / "release")
    parser.add_argument("--worlds", type=pathlib.Path, default=common.ROOT / "build" / "old-worlds")
    parser.add_argument("--parallel", type=int, default=2)
    options = parser.parse_args()
    if not options.accept_eula:
        parser.error("the servers only start if you accept the Minecraft EULA, with --accept-eula")

    def test(target):
        report = common.Report(target)
        try:
            jars = [jar for jar in options.jars.resolve().glob("*.jar") if re.fullmatch(rf"hosts-delight-{re.escape(TARGETS[target][3])}-\d+\.\d+\.\d+\.jar", jar.name)]
            if len(jars) != 1:
                raise RuntimeError(f"Expected one jar for {TARGETS[target][3]} in {options.jars}, found {[jar.name for jar in jars]}")
            tests = common.data_from(jars[0], r"(.*gametest.*)")
            report.check("the jar has no tests in it", not tests, tests)
            Test(target, jars[0], options.worlds.resolve(), report).run()
        except Exception as problem:
            traceback.print_exc()
            report.check("the test runs to the end", False, problem)
        return report

    with concurrent.futures.ThreadPoolExecutor(options.parallel) as pool:
        reports = list(pool.map(test, options.only))
    print()
    for report in reports:
        print(f"{report.name}: {report.passed} ok, {len(report.failed)} FAILED" + "".join(f"\n    {what}" for what in report.failed))
    sys.exit(any(report.failed for report in reports))


if __name__ == "__main__":
    main()
