<div align="center">

<img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/banner.gif" alt="Host's Delight: Cooking monsters? How rude. Cook dinner for them instead!" width="100%">

<a href="https://fabricmc.net/use/"><img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/fabric.png" alt="Runs on Fabric" height="40"></a>
<a href="https://neoforged.net/"><img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/neoforge.png" alt="Runs on NeoForge" height="40"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/lts-26.x.png" alt="Minecraft 26.x, long-term support" height="40">

</div>

> [!NOTE]
> You are on the **`26.x`** branch, the long-term support (LTS) version of Host's Delight for Minecraft 26.1 to 26.4.1 on Fabric and NeoForge. Everything about the mod is in the [main README](https://github.com/ISenseHostility/Hosts-Delight#readme).

**Host's Delight** is an addon for Farmer's Delight that turns the usual idea around: set a table at night, light the candles, ring the bell, and cook dinner *for* the monsters.

## Installation

| Loader | Minecraft | Also needs |
| --- | --- | --- |
| [Fabric](https://fabricmc.net/use/) | 26.1 to 26.1.2, 26.2, 26.3, 26.4 to 26.4.1 | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| [NeoForge](https://neoforged.net/) | 26.1.2, 26.2, 26.3, 26.4.1 | [Farmer's Delight: NeoForge](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-modern-neoforge), an unofficial port (there is no official one for 26 yet) |

There is a file for each Minecraft version and loader.

## Building

You need Java 25.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Builds both loaders for the newest version, into `fabric/build/libs` and `neoforge/build/libs` |
| `./gradlew build -Pmc=26.1` | The same for another version. Every file in `versions/` is one, and `-Pmc` works with all commands |
| `./build-all.sh` | Builds everything, into `build/release` |
| `./gradlew :fabric:runClient` or `:neoforge:runClient` | Starts the game with Farmer's Delight and the mod |
| `./gradlew :fabric:runGameTestServer` or `:neoforge:runGameTestServer` | Plays out the automated dinners in `common/src/gametest`. Add `-Pgametests=<name>` for just some of them |

The code both loaders share is in `common/`, and each loader compiles it by itself. What differs between loaders is behind `hostsdelight.Platform`, and what differs between Minecraft versions is in the `src/before_<version>` and `src/from_<version>` folders.

© 2026 ISenseHostility, under the [MIT License](LICENSE)
