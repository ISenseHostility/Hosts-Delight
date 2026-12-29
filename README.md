<div align="center">

<img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/banner.gif" alt="Host's Delight: Cooking monsters? How rude. Cook dinner for them instead!" width="100%">

<a href="https://fabricmc.net/use/"><img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/fabric.png" alt="Runs on Fabric" height="40"></a>
<a href="https://files.minecraftforge.net/"><img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/forge.png" alt="Runs on Forge" height="40"></a>
<a href="https://neoforged.net/"><img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/neoforge.png" alt="Runs on NeoForge" height="40"></a>
<img src="https://raw.githubusercontent.com/ISenseHostility/Hosts-Delight/main/branding/badges/lts-1.20.1.png" alt="Minecraft 1.20.1, long-term support" height="40">

</div>

> [!NOTE]
> You are on the **`1.20.1`** branch, the long-term support (LTS) version of Host's Delight for Minecraft 1.20.1 on Fabric, Forge and NeoForge. Everything about the mod is in the [main README](https://github.com/ISenseHostility/Hosts-Delight#readme).

**Host's Delight** is an addon for Farmer's Delight that turns the usual idea around: set a table at night, light the candles, ring the bell, and cook dinner *for* the monsters.

## Installation

| Loader | Also needs |
| --- | --- |
| [Forge](https://files.minecraftforge.net/) 47.1 or newer, or [NeoForge](https://neoforged.net/) 47.1 (the same file) | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) 1.3.1 or newer |
| [Fabric](https://fabricmc.net/use/) | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated) 2.5 or newer, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |

## Building

You need Java 21 to run Gradle. It gets Java 17, which the mod is compiled for, by itself.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Builds both loaders, into `fabric/build/libs` and `forge/build/libs` |
| `./gradlew :fabric:runClient` or `:forge:runClient` | Starts the game with Farmer's Delight and the mod |
| `./gradlew :fabric:runGameTestServer` or `:forge:runGameTestServer` | Plays out the automated dinners in `common/src/gametest` |
| `./gradlew :forge:runGameTestServer -Pneoforge` | The same on NeoForge |

The code both loaders share is in `common/`, and each loader compiles it by itself. What differs between them is behind `hostsdelight.Platform`.

© 2026 ISenseHostility, under the [MIT License](LICENSE)
