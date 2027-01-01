"""What test_jars.py and client_test.py share: the versions, downloads, and reading and writing the game's files."""
import gzip
import json
import os
import pathlib
import re
import shutil
import struct
import subprocess
import threading
import time
import urllib.error
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
MOD = "hostsdelight"
AGENT = "hosts-delight-tests"


def java(version):
    """The java of this version: from JAVA_HOME_<version>, or the usual place on Linux."""
    home = os.environ.get(f"JAVA_HOME_{version}")
    if home:
        return pathlib.Path(home)
    found = sorted(pathlib.Path("/usr/lib/jvm").glob(f"*{version}*/bin/javac"))
    if not found:
        raise SystemExit(f"Java {version} is missing. Install it, or set JAVA_HOME_{version}.")
    return found[0].parent.parent


def version_key(version):
    return [int(part) for part in version.split(".")]


def before(mc, other):
    return version_key(mc) < version_key(other)


# ---- Downloads ----

def fetch(url, tries=5):
    for attempt in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": AGENT}), timeout=120) as response:
                return response.read()
        except (urllib.error.URLError, TimeoutError, ConnectionError) as problem:
            if isinstance(problem, urllib.error.HTTPError) and problem.code in (400, 403, 404) or attempt == tries - 1:
                raise
            time.sleep(20 * (attempt + 1))


def fetch_json(url):
    return json.loads(fetch(url))


_downloads = threading.Lock()


def download(url, folder, name=None):
    target = pathlib.Path(folder) / (name or urllib.request.unquote(url.rsplit("/", 1)[1]))
    with _downloads:
        if not target.exists():
            target.parent.mkdir(parents=True, exist_ok=True)
            part = target.with_name(target.name + ".part")
            part.write_bytes(fetch(url))
            part.rename(target)
    return target


def from_modrinth(project, mc, loader, folder):
    """The newest version of a mod for this Minecraft version and loader."""
    query = f'?loaders=%5B%22{loader}%22%5D&game_versions=%5B%22{mc}%22%5D'
    versions = fetch_json(f"https://api.modrinth.com/v2/project/{project}/version{query}")
    if not versions:
        raise RuntimeError(f"{project} has no version for {loader} {mc}")
    newest = max(versions, key=lambda version: version["date_published"])
    file = next((file for file in newest["files"] if file["primary"]), newest["files"][0])
    return download(file["url"], folder)


def unofficial_farmers_delight(mc, folder):
    """The port of Farmer's Delight that the NeoForge 26 jars need. Each of its files is for one Minecraft version."""
    files = fetch_json("https://www.curseforge.com/api/v1/mods/1707272/files?pageIndex=0&pageSize=50&sort=dateCreated&sortDescending=true&removeAlphas=false")["data"]
    file = next(file for file in files if mc in file["gameVersions"])
    return download(f"https://cursemaven.com/curse/maven/fd-1707272/{file['id']}/fd-1707272-{file['id']}.jar", folder)


# ---- NBT ----

class Tag:
    """A number, string, array or list that remembers which kind of tag it was. Compounds are plain dicts."""

    def __init__(self, kind, value, of=0):
        self.kind, self.value, self.of = kind, value, of

    def __eq__(self, other):
        return plain(self) == plain(other)

    def __repr__(self):
        return repr(plain(self))


NUMBERS = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}
ARRAYS = {7: "b", 11: "i", 12: "q"}


def plain(tag):
    """The same data in ordinary Python types, to look things up in."""
    if isinstance(tag, dict):
        return {key: plain(value) for key, value in tag.items()}
    if isinstance(tag, Tag):
        return [plain(value) for value in tag.value] if tag.kind == 9 else tag.value
    return tag


def _read(data, at, kind):
    if kind in NUMBERS:
        size = struct.calcsize(NUMBERS[kind])
        return Tag(kind, struct.unpack_from(NUMBERS[kind], data, at)[0]), at + size
    if kind in ARRAYS:
        length, = struct.unpack_from(">i", data, at)
        shape = f">{length}{ARRAYS[kind]}"
        return Tag(kind, list(struct.unpack_from(shape, data, at + 4))), at + 4 + struct.calcsize(shape)
    if kind == 8:
        length, = struct.unpack_from(">H", data, at)
        return Tag(8, data[at + 2:at + 2 + length].decode("utf-8", "surrogatepass")), at + 2 + length
    if kind == 9:
        of, length = struct.unpack_from(">bi", data, at)
        at += 5
        values = []
        for _ in range(length):
            value, at = _read(data, at, of)
            values.append(value)
        return Tag(9, values, of), at
    if kind == 10:
        compound = {}
        while data[at]:
            length, = struct.unpack_from(">H", data, at + 1)
            name = data[at + 3:at + 3 + length].decode()
            compound[name], at = _read(data, at + 3 + length, data[at])
        return compound, at + 1
    raise ValueError(f"Unknown tag {kind}")


def _write(tag):
    if isinstance(tag, dict):
        out = b""
        for name, value in tag.items():
            key = name.encode()
            out += struct.pack(">bH", 10 if isinstance(value, dict) else value.kind, len(key)) + key + _write(value)
        return out + b"\0"
    if tag.kind in NUMBERS:
        return struct.pack(NUMBERS[tag.kind], tag.value)
    if tag.kind in ARRAYS:
        return struct.pack(f">i{len(tag.value)}{ARRAYS[tag.kind]}", len(tag.value), *tag.value)
    if tag.kind == 8:
        text = tag.value.encode("utf-8", "surrogatepass")
        return struct.pack(">H", len(text)) + text
    return struct.pack(">bi", tag.of, len(tag.value)) + b"".join(map(_write, tag.value))


def parse_nbt(data):
    if data[:2] == b"\x1f\x8b":
        data = gzip.decompress(data)
    length, = struct.unpack_from(">H", data, 1)
    return _read(data, 3 + length, 10)[0]


def read_nbt(file):
    return parse_nbt(pathlib.Path(file).read_bytes())


def write_nbt(file, compound):
    pathlib.Path(file).parent.mkdir(parents=True, exist_ok=True)
    pathlib.Path(file).write_bytes(gzip.compress(b"\x0a\0\0" + _write(compound)))


def guestbooks_file(world):
    """Where this world keeps the Guestbooks. It depends on the Minecraft version. None if nobody has one."""
    world = pathlib.Path(world)
    found = [file for file in [*world.rglob(f"data/{MOD}/guestbooks.dat"), *world.rglob(f"{MOD}_guestbooks.dat")]]
    return found[0] if found else None


def read_books(world):
    file = guestbooks_file(world)
    return plain(read_nbt(file))["data"]["books"] if file else {}


# ---- Jars ----

def data_from(jar, pattern):
    """The names of files in a jar that match, as what is between the brackets of the pattern."""
    with zipfile.ZipFile(jar) as archive:
        return sorted(match.group(1) for name in archive.namelist() if (match := re.fullmatch(pattern, name)))


def last_release():
    """The version of the newest published release, and the commits it was built from."""
    releases = json.loads((ROOT / "releases.json").read_text())
    published = [version for version, release in releases.items() if release["status"] == "published"]
    newest = max(published, key=version_key)
    return newest, releases[newest]["commits"]


def branch_of(mc):
    return "26.x" if mc.startswith("26.") else "1.20.1" if mc == "1.20.1" else "main"


_exports = threading.Lock()


def export(commit, folder):
    """A copy of the project as it was in this commit."""
    folder = pathlib.Path(folder)
    with _exports:  # Two tests can need the same copy
        if not folder.exists():
            part = folder.with_name(folder.name + ".part")
            shutil.rmtree(part, ignore_errors=True)
            part.mkdir(parents=True)
            archive = subprocess.run(["git", "archive", commit], cwd=ROOT, check=True, capture_output=True).stdout
            subprocess.run(["tar", "x"], cwd=part, input=archive, check=True)
            part.rename(folder)
    return folder


# ---- Reporting ----

class Report:
    """Prints how each check went, and remembers what failed."""
    _lock = threading.Lock()

    def __init__(self, name):
        self.name, self.failed, self.passed = name, [], 0

    def check(self, what, good, detail=""):
        with self._lock:
            print(f"[{self.name}] {'ok    ' if good else 'FAILED'} {what}{'' if good or detail == '' else f': {detail}'}", flush=True)
        if good:
            self.passed += 1
        else:
            self.failed.append(what)
        return good

    def say(self, text):
        with self._lock:
            print(f"[{self.name}] {text}", flush=True)
