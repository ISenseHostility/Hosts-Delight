# Host's Delight

A Farmer's Delight addon for Minecraft 1.21.1 (NeoForge). Every monster addon has you cook the mobs. In this one, you cook *for* them.

## Hosting a dinner

1. Place **Supper Tables** and put a **Dining Chair** against each one. Chairs turn to face the table by themselves. Both come in every vanilla wood, and tables of different woods join up.
2. Right-click a table with food to serve it. Each table block holds one plate.
3. Place a **Candelabra** within 10 blocks of where the bell will be and light it with flint and steel.
4. After dark, right-click the **Dinner Bell**. Mobs within 48 blocks that like something on the table, and can walk to it, will come and sit down.
5. Refill plates to keep the evening going. More guests come for as long as there is food they like.

Food tooltips say which guests like a dish and which would be insulted by it.

## The guests

| Guest | Likes | Insulted by | Leaves |
|---|---|---|---|
| Zombie, Husk | Stews and hearty meals, Leftover Hash, Duskbell Risotto | Rotten flesh, dog food | Tends crops near the table until dawn, or leaves a small gift if there are none |
| Skeleton, Stray, Bogged | Milky food, suspicious stew, Moonmilk Chowder, Duskbell Risotto | Bone broth | 8 arrows carrying the effect of the meal |
| Creeper | Spicy or fizzy food: Blazing Chili, Gunpowder Fizz, apple cider, nether salad | Raw fish (it smells of cats) | A Contained Burp (3 from a charged creeper), which clears a 3x3x3 hole and drops every block |
| Spider, Cave Spider | Sticky sweets: Sticky Bun, Candied Duskbells, honey, cookies, pie slices | Spider eyes | 2 to 4 Silk Wraps |
| Enderman | Fruit and chorus: Chorus Compote, Candied Duskbells, fruit salad, melon juice | Anything with pumpkin | 8 blocks or plants from an overworld biome the host has never visited (any biome once they have seen them all) |
| Witch | Anything odd: Swamp Gumbo, Mulled Duskbell, raw duskbells, suspicious stew, pufferfish, poisonous potatoes | Milk | Stirs a random potion effect into another dish on the tables, or leaves a potion if there is none |
| Phantom | Warm drinks: Lullaby Tea, Mulled Duskbell, hot cocoa | Raw fish | Resets the insomnia of the host and everyone at the table |

Every one of them will come for a **Midnight Platter**.

**Silk Wrap:** craft one with up to 8 of the same meal, and those meals stack to 64.

Creepers and phantoms will not take a chair with a cat within 6 blocks. Phantoms also need open sky above the chair, and endermen will not sit out in the rain. Witches ignore the bell during a raid. A skeleton and a creeper seated side by side may fight, and a creeper that loses drops a music disc.

## Duskbells

A crop for people who stay up. Duskbells grow only at night, under the open sky, and twice as fast at full moon as at new moon. Sleep through the night and they stand still.

- **Seeds** come from wild duskbells, which grow in forests, taigas and swamps, or now and then from a zombie who has no crops to tend.
- **The flowers open after dark** and glow. Right-click to pick them, and the plant grows back. By day they are closed: you can't pick them, and breaking the plant gives only seeds.
- A zombie guest tends duskbells like any other crop.

They go into four dishes, all made in a Cooking Pot:

| Dish | Made from | Gives |
|---|---|---|
| Duskbell Risotto | Duskbell, rice, onion, milk | Regeneration, also on a skeleton's arrows |
| Candied Duskbells (2) | 2 duskbells, sugar, honey bottle | Absorption |
| Mulled Duskbell | Duskbell, sweet berries, sugar | Invisibility |
| Midnight Platter | 2 duskbells, cooked meat, bread, fruit, milk | Nourishment, and any guest you like |

## Regulars and the Guestbook

Everyone who eats at your table is remembered. When you ring the bell on a later night and there is a free chair with something they like, they walk in out of the dark again, even if they burnt up or despawned in the meantime. They only appear where monsters could spawn, so a well-lit home stays safe, but leave them some darkness 12 to 32 blocks out.

A guest who has eaten with you on **3 different nights** becomes a **regular**. A regular:

- gets a name and a napkin of its own, laid beside its plate,
- never attacks you again, even when the truce breaks,
- leaves twice as much. A regular zombie tends crops twice as fast, a witch's effects last twice as long, and a phantom also leaves a membrane,
- goes home after dinner, before the sun comes up.

Name a mob with a name tag and it keeps that name as a regular, and stays around after dinner. **Hit a regular and you lose it.** It is also gone for good if any player kills it. If anything else does, it comes back.

The **Guestbook** (a Book and Quill and a Canvas) lists your guests, how close each one is to becoming a regular, and what every kind of guest has enjoyed or taken as an insult. Each player sees their own guests, and losing the book loses nothing. The Warden has a page too, but it is nobody's regular.

## Dinner with the Warden

In the Deep Dark, nobody answers the bell but the Warden.

1. Serve at least 5 different meals on tables within 8 blocks of the candelabra. Anything in Farmer's Delight's `meals` tag counts, and no chairs are needed.
2. Ring the bell at night, as for any dinner. The Warden climbs out of the ground and eats every meal.
3. **Keep quiet.** Any sound a player makes within 16 blocks of the candelabra counts, if a Warden could hear it. It forgives two and comes for you on the third. Sneaking and wool help, as they always do.
4. When the last plate is empty it leaves 2 to 4 echo shards, a sculk catalyst and one rare find, such as a Swift Sneak book or an armor trim.

Each player can host the Warden once a night.

## The truce

No mob will go after anyone within 8 blocks of the candelabra while dinner is on. It ends badly if:

- you hurt a guest,
- you make a third noise at the Warden's table,
- the candles go out (a set burns for 5 minutes; replace burnt ones with any candle),
- a guest is left sitting in front of an empty plate, or
- a guest sees something insulting on any of the tables.

Guests who got their meal leave people alone for 5 minutes, unless you hit them.

## Changing things

- **Settings:** `config/hostsdelight-common.toml`, or the in-game mod list.
- **Tastes:** the item tags `hostsdelight:guest_likes/<guest>` and `hostsdelight:guest_hates/<guest>`, where `<guest>` is `zombie`, `skeleton`, `creeper`, `spider`, `enderman`, `witch` or `phantom`. Use a datapack to add food from other mods.
- **The Warden's feast:** the item tag `hostsdelight:warden_feast`.
- **Zombie and Warden gifts:** the loot tables `hostsdelight:gifts/zombie` and `hostsdelight:gifts/warden`.
- **Witch effects:** the mob effect tag `hostsdelight:witch_seasonings`.
- **Wild duskbells:** the biome tag `hostsdelight:has_wild_duskbells`.
- **Enderman gifts:** the biome data map `hostsdelight:enderman_souvenirs`. It works for the overworld biomes that the Adventuring Time advancement tracks.

## Building

Needs Java 21.

- `./gradlew build` puts the jar in `build/libs`.
- `./gradlew runClient` starts the game with the mod and Farmer's Delight.
- `./gradlew runGameTestServer` plays out the automated dinners in `src/gametest`.
