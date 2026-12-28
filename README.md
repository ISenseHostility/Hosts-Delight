# Host's Delight

A Farmer's Delight addon for Minecraft 1.21.1 (NeoForge). Every monster addon has you cook the mobs. In this one, you cook *for* them.

## Hosting a dinner

1. Place **Supper Tables** and put a **Dining Chair** against each one. Chairs turn to face the table by themselves.
2. Right-click a table with food to serve it. Each table block holds one plate.
3. Place a **Candelabra** within 10 blocks of where the bell will be and light it with flint and steel.
4. After dark, right-click the **Dinner Bell**. Mobs within 48 blocks that like something on the table, and can walk to it, will come and sit down.
5. Refill plates to keep the evening going. More guests come for as long as there is food they like.

Food tooltips say which guests like a dish and which would be insulted by it.

## The guests

| Guest | Likes | Insulted by | Leaves |
|---|---|---|---|
| Zombie, Husk | Stews and hearty meals, Leftover Hash | Rotten flesh, dog food | Tends crops near the table until dawn, or leaves a small gift if there are none |
| Skeleton, Stray, Bogged | Milky food, suspicious stew, Moonmilk Chowder | Bone broth | 8 arrows carrying the effect of the meal |
| Creeper | Spicy or fizzy food: Blazing Chili, Gunpowder Fizz, apple cider, nether salad | Raw fish (it smells of cats) | A Contained Burp (3 from a charged creeper), which clears a 3x3x3 hole and drops every block |

Creepers will not take a chair with a cat within 6 blocks. A skeleton and a creeper seated side by side may fight, and a creeper that loses drops a music disc.

## The truce

No mob will go after anyone within 8 blocks of the candelabra while dinner is on. It ends badly if:

- you hurt a guest,
- the candles go out (a set burns for 5 minutes; replace burnt ones with any candle),
- a guest is left sitting in front of an empty plate, or
- a guest sees something insulting on any of the tables.

Guests who got their meal leave people alone for 5 minutes, unless you hit them.

## Changing things

- **Settings:** `config/hostsdelight-common.toml`, or the in-game mod list.
- **Tastes:** the item tags `hostsdelight:guest_likes/<guest>` and `hostsdelight:guest_hates/<guest>`, where `<guest>` is `zombie`, `skeleton` or `creeper`. Use a datapack to add food from other mods.
- **Zombie gifts:** the loot table `hostsdelight:gifts/zombie`.

## Building

Needs Java 21.

- `./gradlew build` puts the jar in `build/libs`.
- `./gradlew runClient` starts the game with the mod and Farmer's Delight.
- `./gradlew runGameTestServer` plays out the automated dinners in `src/gametest`.
