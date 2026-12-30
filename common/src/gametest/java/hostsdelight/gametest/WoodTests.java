package hostsdelight.gametest;

import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlock;
import hostsdelight.block.Wood;
import hostsdelight.guest.Dinners;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.RingResult;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModItems;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;

import static hostsdelight.gametest.DinnerTests.ARENA;
import static hostsdelight.gametest.DinnerTests.floor;
import static hostsdelight.gametest.DinnerTests.guest;
import static hostsdelight.gametest.DinnerTests.night;
import static hostsdelight.gametest.DinnerTests.table;

/** Tables and chairs do the same job in every wood. */
public class WoodTests {
    private static final String WOODS = "woods";

    @BeforeBatch(batch = WOODS)
    public static void beforeWoods(ServerLevel level) {
        night(level);
    }

    @GameTest(template = ARENA, batch = WOODS)
    public static void everyWoodMakesItsOwnFurniture(GameTestHelper helper) {
        ItemStack canvas = new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.CANVAS.get()), stick = new ItemStack(Items.STICK), none = ItemStack.EMPTY;
        for (Wood wood : Wood.ALL) {
            ItemStack slab = part(wood, "slab"), fence = part(wood, "fence"), planks = part(wood, "planks");
            ItemStack tables = craft(helper, none, canvas, none, slab, slab, slab, fence, none, fence);
            helper.assertTrue(tables.is(ModItems.SUPPER_TABLES.get(wood).get()) && tables.getCount() == 3, wood + " slabs made " + tables);
            ItemStack chairs = craft(helper, stick, none, none, planks, canvas, planks, stick, none, stick);
            helper.assertTrue(chairs.is(ModItems.DINING_CHAIRS.get(wood).get()) && chairs.getCount() == 2, wood + " planks made " + chairs);
            for (Block block : List.of(ModBlocks.SUPPER_TABLES.get(wood).get(), ModBlocks.DINING_CHAIRS.get(wood).get())) {
                helper.assertTrue(block.defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE), block + " should be quick to chop");
                List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, ItemStack.EMPTY);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()), block + " dropped " + drops);
            }
        }
        ItemStack oak = part(Wood.OAK, "slab"), birch = part(Wood.BIRCH, "slab"), fence = part(Wood.OAK, "fence");
        helper.assertTrue(craft(helper, none, canvas, none, oak, birch, oak, fence, none, fence).isEmpty(), "a table is made of one wood");
        helper.succeed();
    }

    /** Every kind of planks in the game, so that a new one can't be forgotten again. */
    @GameTest(template = ARENA, batch = WOODS)
    public static void everyWoodOfTheGameIsHere(GameTestHelper helper) {
        List<String> planks = BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith("_planks")).map(Identifier::getPath).sorted().toList();
        helper.assertValueEqual(Wood.ALL.stream().map(wood -> wood.name().toLowerCase(Locale.ROOT) + "_planks").sorted().toList(), planks, "woods");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = WOODS)
    public static void oakKeepsTheNameItHadBeforeOtherWoods(GameTestHelper helper) {
        helper.assertValueEqual(BuiltInRegistries.BLOCK.getKey(ModBlocks.SUPPER_TABLES.get(Wood.OAK).get()), HostsDelight.id("supper_table"), "oak table");
        helper.assertValueEqual(BuiltInRegistries.BLOCK.getKey(ModBlocks.DINING_CHAIRS.get(Wood.OAK).get()), HostsDelight.id("dining_chair"), "oak chair");
        helper.succeed();
    }

    /** One long table with a place in every wood, and someone in every chair. */
    @GameTest(template = ARENA, batch = WOODS, timeoutTicks = 1600)
    public static void guestsSitDownAtEveryWood(GameTestHelper helper) {
        floor(helper);
        Wood[] woods = Wood.ALL.toArray(Wood[]::new);
        // Two rows, as the candlelight does not reach the ends of a single one.
        for (int i = 0; i < woods.length; i++) {
            BlockPos table = place(i);
            helper.setBlock(table, ModBlocks.SUPPER_TABLES.get(woods[i]).get());
            helper.setBlock(i < 6 ? table.south() : table.north(), ModBlocks.DINING_CHAIRS.get(woods[i]).get().defaultBlockState()
                    .setValue(DiningChairBlock.FACING, i < 6 ? Direction.NORTH : Direction.SOUTH));
            table(helper, table).setDish(new ItemStack(ModItems.LEFTOVER_HASH.get()));
        }
        for (int i = 0; i < woods.length; i++) {
            helper.assertBlockProperty(place(i), SupperTableBlock.WEST, i != 0 && i != 6);
            helper.assertBlockProperty(place(i), SupperTableBlock.EAST, i != 5 && i != woods.length - 1);
        }
        helper.setBlock(new BlockPos(10, 2, 10), ModBlocks.CANDELABRA.get().defaultBlockState().setValue(CandelabraBlock.LIT, true));
        helper.setBlock(new BlockPos(13, 2, 10), ModBlocks.DINNER_BELL.get());
        List<Mob> guests = Stream.iterate(0, i -> i + 1).limit(woods.length).map(i -> guest(helper, Game.ZOMBIE, new BlockPos(5 + i, 2, i < 6 ? 17 : 3))).toList();
        HostsConfig.MAX_GUESTS.set(woods.length);
        helper.runAfterDelay(5, () -> helper.assertValueEqual(Dinners.ring(helper.getLevel(), helper.absolutePos(new BlockPos(13, 2, 10)),
                helper.makeMockPlayer(GameType.SURVIVAL)), RingResult.STARTED, "bell"));
        boolean[] ate = new boolean[woods.length];
        helper.onEachTick(() -> {
            for (int i = 0; i < ate.length; i++) {
                ate[i] |= GuestState.of(guests.get(i)).phase() == GuestState.Phase.LEAVING;
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < ate.length; i++) {
                helper.assertTrue(ate[i], "guest " + i + " has not eaten yet");
            }
        });
    }

    private static BlockPos place(int i) {
        return i < 6 ? new BlockPos(7 + i, 2, 12) : new BlockPos(1 + i, 2, 8);
    }

    private static ItemStack part(Wood wood, String part) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(wood.name().toLowerCase(Locale.ROOT) + "_" + part)));
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        ServerLevel level = helper.getLevel();
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }
}
