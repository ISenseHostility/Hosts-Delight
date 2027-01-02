<div align="center">

<img src="branding/banner.gif" alt="Host's Delight: Cooking monsters? How rude. Cook dinner for them instead!" width="100%">

[![Downloads on CurseForge](https://img.shields.io/curseforge/dt/1916058?style=for-the-badge&logo=curseforge&logoColor=white&label=Downloads&labelColor=2b0f18&color=f16436)](https://www.curseforge.com/minecraft/mc-mods/hosts-delight)
[![Minecraft LTS: 1.20.1, 1.21.1 and 26.x](https://img.shields.io/badge/Minecraft%20LTS-1.20.1%20%C2%B7%201.21.1%20%C2%B7%2026.x-8a6fe0?style=for-the-badge&labelColor=2b0f18)](#supported-versions)
[![Mod loaders: Fabric, Forge and NeoForge](https://img.shields.io/badge/Loaders-Fabric%20%C2%B7%20Forge%20%C2%B7%20NeoForge-f2a53c?style=for-the-badge&labelColor=2b0f18)](#supported-versions)
[![Build](https://img.shields.io/github/actions/workflow/status/ISenseHostility/Hosts-Delight/build.yml?branch=main&style=for-the-badge&label=Build&labelColor=2b0f18&color=5fa04a)](https://github.com/ISenseHostility/Hosts-Delight/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-c23a3a?style=for-the-badge&labelColor=2b0f18)](LICENSE)

<a href="https://www.curseforge.com/minecraft/mc-mods/hosts-delight"><img src="branding/badges/curseforge.png" alt="Download on CurseForge" height="40"></a>
<br>
<a href="https://fabricmc.net/use/"><img src="branding/badges/fabric.png" alt="Runs on Fabric" height="40"></a>
<a href="https://files.minecraftforge.net/"><img src="branding/badges/forge.png" alt="Runs on Forge" height="40"></a>
<a href="https://neoforged.net/"><img src="branding/badges/neoforge.png" alt="Runs on NeoForge" height="40"></a>
<a href="#installation"><img src="branding/badges/requires-farmers-delight.png" alt="Requires Farmer's Delight" height="40"></a>
<br>
<a href="#supported-versions"><img src="branding/badges/lts-1.20.1.png" alt="Minecraft 1.20.1, long-term support" height="40"></a>
<a href="#supported-versions"><img src="branding/badges/lts-1.21.1.png" alt="Minecraft 1.21.1, long-term support" height="40"></a>
<a href="#supported-versions"><img src="branding/badges/lts-26.x.png" alt="Minecraft 26.x, long-term support" height="40"></a>

[Features](#features) · [First dinner](#first-dinner) · [Guests](#guests) · [Truce](#truce) · [Regulars](#regulars) · [Warden](#warden) · [Duskbells](#duskbells) · [Recipes](#recipes) · [Installation](#installation) · [Supported versions](#supported-versions) · [FAQ](#faq) · [Building](#building)

</div>

<a name="about"></a>
<img src="branding/headers/about.gif" alt="About" width="100%">

**Host's Delight** is an addon for [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) that turns the usual idea around. Plenty of mods let you cook the monsters. In this one, you cook *for* them: set a table at night, light the candles, ring the bell, and see who comes in out of the dark. Feed your guests well and they keep the peace, leave a gift, and one day come back with a name.

<div align="center">
<img src="branding/in-game/dinner.gif" alt="In the game: a zombie, a skeleton, a creeper, a spider and a witch walk in, sit down, eat, and leave their gifts" width="720">
</div>

<a name="features"></a>
<img src="branding/headers/features.gif" alt="Features" width="100%">

- **🕯️ Dinner parties for monsters:** Supper Tables, Dining Chairs, a Candelabra and a Dinner Bell are all it takes. Tables join up, chairs turn to the table by themselves, and both come in every vanilla wood.
- **🧟 Eight guests, eight tastes:** every kind of mob has dishes it loves, dishes it takes as an insult, and a gift of its own. Food tooltips tell you who likes what.
- **🤝 A truce by candlelight:** nobody goes after anyone near the candles while dinner is on. Be a bad host and it ends badly.
- **📖 Regulars:** guests who keep coming back get a name and a napkin, leave twice as much, and never turn on you. The Guestbook keeps track.
- **🤫 Dinner with the Warden:** in the Deep Dark only one guest answers the bell. Keep very, very quiet.
- **🌙 Duskbells:** a glowing crop that grows only at night, for people who stay up.
- **🍲 Fifteen dishes** for the Cooking Pot, from Leftover Hash to Gunpowder Fizz.
- **🧺 Help in the kitchen:** hoppers and droppers serve food, hoppers take the gifts away, and a comparator tells you what is on the plate.
- **🏆 Advancements** for a first dinner, a first regular, every kind of guest, and a Warden who heard nothing.
- **⚙️ Yours to change:** the settings are in a config file, and tastes, gifts and biomes are plain data packs.

<a name="first-dinner"></a>
<img src="branding/headers/first-dinner.gif" alt="Your first dinner" width="100%">

<img src="branding/first-dinner.gif" alt="Five steps: cook something your guests like, set the table, light the candles, ring the bell after dark, be a good host" width="100%">

1. **Cook** something your guests like. The [table below](#guests) and the food tooltips tell you what.
2. **Set the table.** Place Supper Tables with a Dining Chair against each one, and right-click a table with food to serve it. Each block of table holds one plate.
3. **Light the candles.** Place a Candelabra within 10 blocks of the bell and light it with flint and steel.
4. **Ring the Dinner Bell** after dark. Mobs within 48 blocks that like something on the table, and can walk to it, come and sit down.
5. **Be a good host.** Refill the plates to keep the evening going: more guests come for as long as there is food they like.

**No time to wait tables?** Point a hopper or a dropper at the side of a Supper Table and it serves the food inside, one dish at a time. A hopper under the table takes away the gifts and leaves the food for your guests. A comparator gives a signal of 7 for a dish, 15 for a gift, and none for an empty plate.

<a name="guests"></a>
<img src="branding/headers/guests.gif" alt="The guests" width="100%">

<img src="branding/guests.gif" alt="Zombie: stews, tends crops. Skeleton: milky food, arrows. Creeper: spice, a burp in a jar. Spider: sweets, silk wraps. Enderman: fruit, souvenirs. Witch: odd things, a surprise. Phantom: warm drinks, sound sleep. Warden: a quiet feast, treasure." width="100%">

| Guest | Likes | Insulted by | Leaves |
| --- | --- | --- | --- |
| **Zombie**, Husk, Frostbite (26.4) | Stews and hearty meals, Leftover Hash, Duskbell Risotto | Rotten flesh, dog food | Tends the crops near the table until dawn, or leaves a small gift if there are none |
| **Skeleton**, Stray, Bogged (1.21.1 and newer), Parched (26.x) | Milky food, suspicious stew, Moonmilk Chowder, Duskbell Risotto, Pumpkin Steamer | Bone broth | 8 arrows carrying the effect of the meal |
| **Creeper** | Spicy or fizzy food: Blazing Chili, Gunpowder Fizz, Ember Toddy, apple cider, nether salad | Raw fish (it smells of cats) | A Contained Burp, or 3 from a charged creeper. It clears a 3x3x3 hole and drops every block |
| **Spider**, Cave Spider | Sticky sweets: Sticky Bun, Candied Duskbells, honey, cookies, pie slices | Spider eyes | 2 to 4 Silk Wraps |
| **Enderman** | Fruit and chorus: Chorus Compote, Candied Duskbells, fruit salad, melon juice | Anything with pumpkin | 8 blocks or plants from an overworld biome you have never visited |
| **Witch** | Anything odd: Swamp Gumbo, Mulled Duskbell, raw duskbells, pufferfish, poisonous potatoes | Milk | Stirs a random potion effect into another dish on the tables, or leaves a potion |
| **Phantom** | Warm drinks: Lullaby Tea, Nightcap, Ember Toddy, Pumpkin Steamer, Mulled Duskbell, hot cocoa | Raw fish | Takes away the insomnia of everyone at the table |
| **Warden** | [Five different meals and silence](#warden) | Noise | Echo shards, a sculk catalyst and a rare find |

A **Midnight Platter** suits every one of them. A **Silk Wrap**, crafted with up to 8 of the same meal, lets those meals stack to 64.

> [!NOTE]
> Creepers and phantoms won't take a chair with a cat within 6 blocks. Phantoms also need open sky above the chair, and endermen won't sit out in the rain. A skeleton and a creeper seated side by side may start a fight, and a creeper that loses drops a music disc.

<a name="truce"></a>
<img src="branding/headers/truce.gif" alt="The truce" width="100%">

No mob goes after anyone within 8 blocks of the candelabra while dinner is on. It ends badly if:

- you hurt a guest,
- a guest sees something insulting on any of the tables,
- a guest is left sitting in front of an empty plate,
- the candles go out (a set burns for 5 minutes; replace burnt ones with any candle), or
- you make a third noise at the Warden's table.

Guests who got their meal leave people alone for another 5 minutes, unless you hit them.

<a name="regulars"></a>
<img src="branding/headers/regulars.gif" alt="Regulars and the Guestbook" width="100%">

Everyone who eats at your table is remembered. Ring the bell on a later night with a free chair and something they like, and they walk in out of the dark again, even if they burnt up or despawned in the meantime. They only appear where monsters could spawn, so leave them some darkness 12 to 32 blocks out.

<div align="center">
<img src="branding/in-game/guestbook.png" alt="Two pages of the Guestbook: a list of guests with names and napkins, and a page about zombies" width="560">
</div>

A guest who has eaten with you on **3 different nights** becomes a **regular**. A regular:

- gets a name and a napkin of its own, laid beside its plate,
- never attacks you again, even when the truce breaks,
- leaves twice as much, and
- goes home after dinner, before the sun comes up.

Name a mob with a name tag and it keeps that name as a regular, and stays around after dinner. **Hit a regular and you lose it**, and if any player kills it, it is gone for good.

The **Guestbook** (a Book and Quill and a Canvas) lists your guests, how close each is to becoming a regular, and what every kind of guest has enjoyed. Each player sees their own, and losing the book loses nothing.

There are **advancements** for good hosts. They go to whoever rang the bell. What your Guestbook already says counts too: open it once, and you get the advancements for every guest and regular in it.

| Advancement | What to do |
| --- | --- |
| **Host's Delight** | Make a Dinner Bell |
| **Dinner Is Served** | Have a guest eat at your table |
| **The Usual, Please** | Have the same guest over until it becomes a regular |
| **Table for Everyone** | Have every kind of guest over for dinner, the Warden too |
| **Not a Sound** | Have the Warden over without letting it hear a thing |

<a name="warden"></a>
<img src="branding/headers/warden.gif" alt="Dinner with the Warden" width="100%">

<img src="branding/in-game/warden.jpg" alt="In the game: a Warden eating at a candlelit table in an ancient city" width="100%">

In the Deep Dark, nobody answers the bell but the Warden.

1. Serve at least 5 different meals on tables within 8 blocks of the candelabra. No chairs needed.
2. Ring the bell at night. The Warden climbs out of the ground and eats every meal.
3. **Keep quiet.** It hears what a Warden always hears, within 16 blocks. It forgives two noises and comes for you on the third. Sneaking and wool help, as they always do.
4. When the last plate is empty it leaves 2 to 4 echo shards, a sculk catalyst and one rare find, such as a Swift Sneak book or an armor trim.

Each player can host the Warden once a night.

<a name="duskbells"></a>
<img src="branding/headers/duskbells.gif" alt="Duskbells" width="100%">

<img src="branding/in-game/duskbells.jpg" alt="In the game: a field of glowing duskbells at night" width="100%">

Duskbells grow only at night, under the open sky, and twice as fast at full moon as at new moon. Sleep through the night and they stand still.

- **Seeds** come from wild duskbells in forests, taigas and swamps, or now and then from a zombie with no crops to tend.
- **The flowers open after dark** and glow. Right-click to pick them, and the plant grows back. By day they are closed, and breaking the plant gives only seeds.

<a name="recipes"></a>
<img src="branding/headers/recipes.gif" alt="Recipes" width="100%">

<details open>
<summary><b>🍲 Cooking Pot</b></summary>

| | Dish | Made from | Gives you |
| :---: | --- | --- | --- |
| <img src="branding/items/leftover_hash.png" width="32"> | Leftover Hash | Cooked meat, potato, onion, bread | Nourishment |
| <img src="branding/items/moonmilk_chowder.png" width="32"> | Moonmilk Chowder | Milk, potato, mushroom, glow berries | Night Vision |
| <img src="branding/items/blazing_chili.png" width="32"> | Blazing Chili | Raw beef, tomato, onion, blaze powder | Fire Resistance |
| <img src="branding/items/gunpowder_fizz.png" width="32"> | Gunpowder Fizz | Sweet berries, gunpowder, sugar | Haste |
| <img src="branding/items/sticky_bun.png" width="32"> | Sticky Bun (2) | Dough, honey bottle, sugar | Speed |
| <img src="branding/items/chorus_compote.png" width="32"> | Chorus Compote | 2 chorus fruit, apple, sugar | Jump Boost |
| <img src="branding/items/swamp_gumbo.png" width="32"> | Swamp Gumbo | Rice, raw fish, onion, slimeball | Water Breathing |
| <img src="branding/items/lullaby_tea.png" width="32"> | Lullaby Tea | 2 oxeye daisies, honey bottle | Slow Falling |
| <img src="branding/items/duskbell_risotto.png" width="32"> | Duskbell Risotto | Rice, duskbell, onion, milk | Regeneration |
| <img src="branding/items/candied_duskbells.png" width="32"> | Candied Duskbells (2) | 2 duskbells, sugar, honey bottle | Absorption |
| <img src="branding/items/mulled_duskbell.png" width="32"> | Mulled Duskbell | Duskbell, sweet berries, sugar | Invisibility |
| <img src="branding/items/nightcap.png" width="32"> | Nightcap | Duskbell, cocoa beans, honey bottle | Resistance |
| <img src="branding/items/ember_toddy.png" width="32"> | Ember Toddy | Blaze powder, sweet berries, honey bottle | Strength |
| <img src="branding/items/pumpkin_steamer.png" width="32"> | Pumpkin Steamer | Pumpkin slice, milk, sugar | Comfort |
| <img src="branding/items/midnight_platter.png" width="32"> | Midnight Platter | 2 duskbells, cooked meat, bread, fruit, milk | Long Nourishment |

</details>

<details>
<summary><b>🪑 Crafting table</b></summary>

| | Item | Made from |
| :---: | --- | --- |
| <img src="branding/items/supper_table.png" width="32"> | Supper Table (3) | A Canvas over 3 slabs, over 2 fences of the same wood |
| <img src="branding/items/dining_chair.png" width="32"> | Dining Chair (2) | 3 sticks and 2 planks of the same wood around a Canvas |
| <img src="branding/items/candelabra.png" width="32"> | Candelabra | 3 candles over 4 copper ingots |
| <img src="branding/items/dinner_bell.png" width="32"> | Dinner Bell | A stick over 2 gold ingots and an iron nugget |
| <img src="branding/items/guestbook.png" width="32"> | Guestbook | Book and Quill, Canvas |

</details>

<a name="gallery"></a>
<img src="branding/headers/gallery.gif" alt="Gallery" width="100%">

| | |
| :---: | :---: |
| <img src="branding/in-game/dining-hall.jpg" alt="Five guests eating in a wooden dining hall"> | <img src="branding/in-game/garden-party.jpg" alt="Seven guests at a long table under cherry trees"> |
| A quiet evening in | The whole neighbourhood |

<a name="installation"></a>
<img src="branding/headers/installation.gif" alt="Installation" width="100%">

Pick the [file for your Minecraft version and loader](https://www.curseforge.com/minecraft/mc-mods/hosts-delight/files) and put it in your `mods` folder, together with what it needs:

| Minecraft | Loader | Also needs |
| --- | --- | --- |
| 26.1 to 26.4.1 | [Fabric](https://fabricmc.net/use/) | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| 26.1.2, 26.2, 26.3, 26.4.1 | [NeoForge](https://neoforged.net/) | [Farmer's Delight: NeoForge](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-modern-neoforge) (unofficial) |
| 1.21.1 | [NeoForge](https://neoforged.net/) | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) |
| 1.21.1 | [Fabric](https://fabricmc.net/use/) | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| 1.20.1 | [Forge](https://files.minecraftforge.net/) or [NeoForge](https://neoforged.net/) | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) |
| 1.20.1 | [Fabric](https://fabricmc.net/use/) | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |

Farmer's Delight should be version 1.3.1 or newer. On Fabric, that is Refabricated 2.5.0 for Minecraft 1.20.1, 3.3.0 for 1.21.1 and 3.6.0 for 26.x.

In multiplayer, both the server and the players need it, just like Farmer's Delight.

<a name="supported-versions"></a>
<img src="branding/headers/supported-versions.gif" alt="Supported versions" width="100%">

Every version below is a long-term support (**LTS**) version: they all get new features and bug fixes.

| Minecraft | Branch | Fabric | Forge | NeoForge | Support |
| --- | --- | :---: | :---: | :---: | --- |
| 26.4.x | [`26.x`](https://github.com/ISenseHostility/Hosts-Delight/tree/26.x) | ✅ |  | ✅ 26.4.1 | **LTS**, latest |
| 26.3 | [`26.x`](https://github.com/ISenseHostility/Hosts-Delight/tree/26.x) | ✅ |  | ✅ | **LTS** |
| 26.2 | [`26.x`](https://github.com/ISenseHostility/Hosts-Delight/tree/26.x) | ✅ |  | ✅ | **LTS** |
| 26.1.x | [`26.x`](https://github.com/ISenseHostility/Hosts-Delight/tree/26.x) | ✅ |  | ✅ 26.1.2 | **LTS** |
| 1.21.1 | [`main`](https://github.com/ISenseHostility/Hosts-Delight/tree/main) | ✅ |  | ✅ | **LTS** |
| 1.20.1 | [`1.20.1`](https://github.com/ISenseHostility/Hosts-Delight/tree/1.20.1) | ✅ | ✅ | ✅ | **LTS** |

The gaps are versions that Farmer's Delight isn't out for: after 1.20.1 there is no Farmer's Delight for Forge. On 26.x there is no official Farmer's Delight for NeoForge yet either, so those files are made for [an unofficial port](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-modern-neoforge). It runs on Minecraft 26.1.2, 26.2, 26.3 and 26.4.1 only.

<a name="configuration"></a>
<img src="branding/headers/configuration.gif" alt="Configuration" width="100%">

The settings are in `config/hostsdelight-common.toml`. On NeoForge 1.21.1 and newer you can also change them from the in-game mod list.

| Setting | Default | What it does |
| --- | --- | --- |
| `truceRadius` | 8 | How many blocks from the candelabra the truce reaches |
| `inviteRange` | 48 | How far away a mob can be and still hear the bell |
| `maxGuests` | 8 | The most guests one dinner can hold at a time |
| `candleSeconds` | 300 | How long a fresh set of candles burns |
| `patienceSeconds` | 60 | How long a dinner waits for another guest before it ends |
| `quarrelChance` | 0.35 | Chance that a skeleton and a creeper side by side start a fight |
| `visitsToBecomeRegular` | 3 | On how many different nights a guest has to eat with you to become a regular |

<a name="compatibility"></a>
<img src="branding/headers/compatibility.gif" alt="Compatibility" width="100%">

Everything about taste is a tag or a loot table, so a data pack can add food from any other mod:

| To change | Edit |
| --- | --- |
| What a guest likes or hates | Item tags `hostsdelight:guest_likes/<guest>` and `hostsdelight:guest_hates/<guest>`, with `zombie`, `skeleton`, `creeper`, `spider`, `enderman`, `witch` or `phantom` |
| Meals the Warden counts | Item tag `hostsdelight:warden_feast` (by default everything in Farmer's Delight's `meals` tag) |
| Zombie and Warden gifts | Loot tables `hostsdelight:gifts/zombie` and `hostsdelight:gifts/warden` |
| What a witch stirs in | Mob effect tag `hostsdelight:witch_seasonings` |
| Where wild duskbells grow | Biome tag `hostsdelight:has_wild_duskbells` |
| Enderman souvenirs | `data/hostsdelight/data_maps/worldgen/biome/enderman_souvenirs.json` |

<a name="faq"></a>
<img src="branding/headers/faq.gif" alt="FAQ" width="100%">

**I rang the bell and nobody came.**<br>
Check that it's night, the candles are lit, and each table with food has a free chair. Then check the tooltips: somebody nearby has to like what you cooked, and be able to walk to the chair.

**Will my guests blow up the dining room?**<br>
Not while the truce holds. Don't hit anyone, don't serve anything insulting, and don't let the plates or the candles run out.

**Do guests burn when the sun comes up?**<br>
The usual rules apply once dinner is over. A regular goes home before sunrise, and one that burns anyway comes back another night.

**Can several players host together?**<br>
Yes. Anyone can serve food and share the truce. The guests go into the book of whoever rang the bell.

**Do my guests vanish if I lose the Guestbook?**<br>
No. The book only shows what the world remembers, so craft a new one.

**Can I add it to an existing world?**<br>
Yes. Wild duskbells only grow in newly explored chunks, but zombies bring seeds too.

**Can I take my world to a newer Minecraft?**<br>
Yes. Guestbooks, regulars, tables and the food on them come along from 1.20.1 to 1.21.1, and from both to 26.x. Only a dish that a witch bewitched on 1.20.1 loses what she put in. Make a backup first, as you always should. If you went to 26.x with version 0.5.0 and lost your Guestbook, it comes back too.

<a name="building"></a>
<img src="branding/headers/building.gif" alt="Building from source" width="100%">

You need Java 21 for this branch, and Java 25 for [`26.x`](https://github.com/ISenseHostility/Hosts-Delight/tree/26.x).

```bash
./gradlew build
```

| Command | What it does |
| --- | --- |
| `./gradlew :fabric:build` or `:neoforge:build` | Builds one loader, into its `build/libs` |
| `./gradlew :fabric:runClient` | Starts the game with Farmer's Delight and the mod |
| `./gradlew :fabric:runGameTestServer` | Plays out the automated dinners in `common/src/gametest` |
| `python3 tools/test_jars.py --accept-eula` | Tests the finished jars of all branches on real servers. Put them in `build/release` first |
| `python3 tools/client_test.py` | Plays through the whole mod in the real game, on every version and loader |

**Branches:** [`main`](https://github.com/ISenseHostility/Hosts-Delight/tree/main) builds Minecraft 1.21.1 for Fabric and NeoForge, [`1.20.1`](https://github.com/ISenseHostility/Hosts-Delight/tree/1.20.1) builds Fabric and Forge, and [`26.x`](https://github.com/ISenseHostility/Hosts-Delight/tree/26.x) builds every 26 version for Fabric and NeoForge.

**Publishing:** the [publish-curseforge](https://github.com/ISenseHostility/Hosts-Delight/actions/workflows/publish-curseforge.yml) workflow builds and tests every version from its branch, then uploads the files to CurseForge. It runs only when you start it, and needs a repository secret named `CURSEFORGE_TOKEN` (a [CurseForge API token](https://legacy.curseforge.com/account/api-tokens)) and a repository variable named `CURSEFORGE_PROJECT_ID`. Tick *Dry run* to check everything without uploading. The changelog comes from `CHANGELOG.md` on each branch.

**Branding:** the images are drawn in code too. See [`branding/`](branding).

<a name="support"></a>
<img src="branding/headers/support.gif" alt="Support" width="100%">

Found a bug, or have an idea for another guest? Open an [issue](https://github.com/ISenseHostility/Hosts-Delight/issues). For a bug, please include your Minecraft, loader and Farmer's Delight versions, and your `latest.log`.

Host's Delight is a fan-made addon. It isn't made or endorsed by the Farmer's Delight team or Mojang.

<img src="branding/footer.gif" alt="Dinner is served. Psst: the Warden can hear you chew." width="100%">

<div align="center">

© 2026 ISenseHostility, under the [MIT License](LICENSE)

</div>
