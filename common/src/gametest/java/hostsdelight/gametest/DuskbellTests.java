package hostsdelight.gametest;

import hostsdelight.HostsDelight;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.DuskbellBlock;
import hostsdelight.guest.GuestType;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import static hostsdelight.gametest.DinnerTests.ARENA;
import static hostsdelight.gametest.DinnerTests.chairFacing;
import static hostsdelight.gametest.DinnerTests.floor;
import static hostsdelight.gametest.DinnerTests.guest;
import static hostsdelight.gametest.DinnerTests.night;
import static hostsdelight.gametest.DinnerTests.ringSoon;
import static hostsdelight.gametest.DinnerTests.table;
import static hostsdelight.gametest.DinnerTests.waitForLight;

/** The crop that keeps the hours of a host, and what can be cooked from it. */
public class DuskbellTests {
    private static final String DUSKBELLS = "duskbells", DAY_AND_NIGHT = "duskbells_day_and_night", GROWTH = "duskbells_growth";
    private static final long NOON = 6000, MIDNIGHT = 18000;
    private static final BlockPos PLANT = new BlockPos(10, 2, 10);

    @BeforeBatch(batch = DUSKBELLS)
    public static void beforeDuskbells(ServerLevel level) {
        night(level);
    }

    @BeforeBatch(batch = DAY_AND_NIGHT)
    public static void beforeDayAndNight(ServerLevel level) {
        night(level);
    }

    @BeforeBatch(batch = GROWTH)
    public static void beforeGrowth(ServerLevel level) {
        night(level);
    }

    // ---- Growing ----

    @GameTest(template = ARENA, batch = GROWTH, skyAccess = true)
    public static void duskbellsGrowOnlyAtNightUnderTheSky(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        plant(helper, 0);
        // Time only changes for as long as this method runs, so the growth is never left to chance.
        at(helper, NOON, () -> helper.assertValueEqual(grownBy(helper, 400), 0, "stages grown at noon"));
        helper.setBlock(PLANT.above(3), Blocks.STONE);
        waitForLight(helper, 20);
        helper.assertFalse(level.canSeeSky(helper.absolutePos(PLANT)), "the plant should be covered");
        at(helper, MIDNIGHT, () -> helper.assertValueEqual(grownBy(helper, 400), 0, "stages grown under a roof"));
        helper.setBlock(PLANT.above(3), Blocks.AIR);
        waitForLight(helper, 20);
        helper.assertTrue(level.canSeeSky(helper.absolutePos(PLANT)), "the roof should be gone");
        int[] grown = new int[2];
        at(helper, MIDNIGHT, () -> grown[0] = grownBy(helper, 6000)); // Day 0 has a full moon,
        at(helper, MIDNIGHT + 4 * 24000, () -> grown[1] = grownBy(helper, 6000)); // and day 4 a new one.
        helper.assertTrue(grown[1] > 200, "duskbells should grow even without a moon, but grew " + grown[1] + " stages");
        helper.assertTrue(grown[0] > grown[1] * 1.4, "a full moon should make them grow faster: " + grown[0] + " and " + grown[1]);
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = DAY_AND_NIGHT, timeoutTicks = 600, skyAccess = true)
    public static void duskbellsOpenAfterDarkAndCloseByDay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        plant(helper, 5);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(PLANT, DuskbellBlock.OPEN, true))
                .thenExecute(() -> {
                    helper.assertValueEqual(level.getBlockState(helper.absolutePos(PLANT)).getLightEmission(), 7, "light of an open flower");
                    Game.setTime(level, 24000 + NOON);
                })
                .thenWaitUntil(() -> helper.assertBlockProperty(PLANT, DuskbellBlock.OPEN, false))
                .thenExecute(() -> {
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    helper.useBlock(PLANT, player);
                    helper.assertBlockProperty(PLANT, DuskbellBlock.AGE, 5);
                    helper.assertItemEntityNotPresent(ModItems.DUSKBELL.get(), PLANT, 4.0);
                    Game.setTime(level, 24000 + MIDNIGHT);
                })
                .thenWaitUntil(() -> helper.assertBlockProperty(PLANT, DuskbellBlock.OPEN, true))
                .thenSucceed();
    }

    /** Nothing but a crop keeps farmland without water from turning to dirt, and dirt from pushing out whatever stood on it. */
    @GameTest(template = ARENA, batch = DUSKBELLS)
    public static void dryFarmlandStaysAsItIsUnderDuskbells(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        plant(helper, 1);
        for (BlockPos soil : List.of(PLANT.below(), PLANT.below().east(2))) {
            BlockPos pos = helper.absolutePos(soil);
            helper.setBlock(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 0));
            for (int i = 0; i < 10; i++) {
                level.getBlockState(pos).randomTick(level, pos, level.getRandom());
            }
        }
        helper.assertBlockPresent(Blocks.DIRT, PLANT.below().east(2));
        helper.assertBlockPresent(Blocks.FARMLAND, PLANT.below());
        helper.assertBlockPresent(ModBlocks.DUSKBELLS.get(), PLANT);
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = DUSKBELLS, timeoutTicks = 300, skyAccess = true)
    public static void pickingLeavesThePlantToGrowBack(GameTestHelper helper) {
        plant(helper, 5);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(PLANT, DuskbellBlock.OPEN, true))
                .thenExecute(() -> {
                    helper.useBlock(PLANT, helper.makeMockPlayer(GameType.SURVIVAL));
                    helper.assertBlockProperty(PLANT, DuskbellBlock.AGE, 2);
                    helper.assertBlockProperty(PLANT, DuskbellBlock.OPEN, false);
                    helper.assertItemEntityPresent(ModItems.DUSKBELL.get(), PLANT, 3.0);
                    helper.assertItemEntityNotPresent(ModItems.DUSKBELL_SEEDS.get(), PLANT, 3.0);
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = DUSKBELLS)
    public static void onlyOpenFlowersAreWorthBreaking(GameTestHelper helper) {
        BlockState ripe = ModBlocks.DUSKBELLS.get().getStateForAge(5);
        for (int i = 0; i < 50; i++) {
            List<ItemStack> young = drops(helper, ModBlocks.DUSKBELLS.get().getStateForAge(4), ItemStack.EMPTY);
            helper.assertTrue(count(young, ModItems.DUSKBELL_SEEDS.get()) == 1 && young.size() == 1, "a young plant gives its seed back, not " + young);
            List<ItemStack> closed = drops(helper, ripe, ItemStack.EMPTY);
            helper.assertTrue(count(closed, ModItems.DUSKBELL_SEEDS.get()) >= 2 && count(closed, ModItems.DUSKBELL.get()) == 0, "closed flowers give only seeds, not " + closed);
            List<ItemStack> open = drops(helper, ripe.setValue(DuskbellBlock.OPEN, true), ItemStack.EMPTY);
            helper.assertTrue(count(open, ModItems.DUSKBELL_SEEDS.get()) >= 2 && count(open, ModItems.DUSKBELL.get()) >= 1, "open flowers give flowers and seeds, not " + open);
            List<ItemStack> wild = drops(helper, ModBlocks.WILD_DUSKBELLS.get().defaultBlockState(), ItemStack.EMPTY);
            helper.assertTrue(count(wild, ModItems.DUSKBELL_SEEDS.get()) >= 1 && count(wild, ModItems.DUSKBELL.get()) == 1, "wild ones get you started, not with " + wild);
        }
        helper.assertValueEqual(count(drops(helper, ModBlocks.WILD_DUSKBELLS.get().defaultBlockState(), new ItemStack(Items.SHEARS)), ModItems.WILD_DUSKBELLS.get()), 1, "wild duskbells cut with shears");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = DUSKBELLS)
    public static void seedsAreSownOnFarmland(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(PLANT.below(), Blocks.FARMLAND);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (BlockPos ground : List.of(PLANT.below(), PLANT.below().east())) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DUSKBELL_SEEDS.get()));
            helper.placeAt(player, player.getMainHandItem(), ground, Direction.UP);
        }
        helper.assertBlockPresent(ModBlocks.DUSKBELLS.get(), PLANT);
        helper.assertBlockNotPresent(ModBlocks.DUSKBELLS.get(), PLANT.east());
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = DUSKBELLS, timeoutTicks = 1600)
    public static void zombiesTendDuskbells(GameTestHelper helper) {
        floor(helper);
        BlockPos table = new BlockPos(10, 2, 10);
        helper.setBlock(table, ModBlocks.SUPPER_TABLE.get());
        helper.setBlock(table.south(), chairFacing(Direction.NORTH));
        helper.setBlock(new BlockPos(10, 2, 7), ModBlocks.CANDELABRA.get().defaultBlockState().setValue(CandelabraBlock.LIT, true));
        helper.setBlock(DinnerTests.BELL, ModBlocks.DINNER_BELL.get());
        table(helper, table).setDish(new ItemStack(ModItems.DUSKBELL_RISOTTO.get()));
        BlockPos crop = new BlockPos(13, 2, 13);
        sow(helper, crop, 0);
        guest(helper, Game.ZOMBIE, new BlockPos(6, 2, 16));
        ringSoon(helper);
        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(crop).getValue(DuskbellBlock.AGE) >= 3, "a zombie should help the duskbells along"));
    }

    // ---- In the wild ----

    @GameTest(template = ARENA, batch = DUSKBELLS)
    public static void duskbellsGrowWildInShadyForests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var placed = ResourceKey.create(Registries.PLACED_FEATURE, HostsDelight.id("patch_wild_duskbells"));
        var feature = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getOrThrow(placed);
        for (ResourceKey<Biome> biome : List.of(Biomes.DARK_FOREST, Biomes.FOREST, Biomes.SWAMP, Biomes.TAIGA, Biomes.DESERT, Biomes.PLAINS)) {
            boolean grows = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome).value().getGenerationSettings().hasFeature(feature.value());
            helper.assertValueEqual(grows, biome != Biomes.DESERT && biome != Biomes.PLAINS, "wild duskbells in " + biome.identifier());
        }
        for (int x = 0; x < 21; x++) {
            for (int z = 0; z < 21; z++) {
                helper.setBlock(new BlockPos(x, 1, z), x < 10 ? Blocks.GRASS_BLOCK : Blocks.STONE);
            }
        }
        // Without the parts that choose a chunk and a place in it, and look for the right biome.
        var patch = new PlacedFeature(feature.value().feature(), feature.value().placement().subList(4, feature.value().placement().size()));
        helper.assertTrue(patch.place(level, level.getChunkSource().getGenerator(), RandomSource.create(5), helper.absolutePos(PLANT)), "the patch should grow");
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(20, 2, 20))) {
            if (helper.getBlockState(pos).is(ModBlocks.WILD_DUSKBELLS.get())) {
                found++;
                helper.assertTrue(helper.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK), "duskbells need soil");
            }
        }
        helper.assertTrue(found >= 2, "found only " + found + " wild duskbells");
        helper.succeed();
    }

    // ---- In the kitchen ----

    @GameTest(template = ARENA, batch = DUSKBELLS)
    public static void everyDishHasSomeoneToServeItTo(GameTestHelper helper) {
        List<Item> dishes = ModItems.ALL.stream().<Item>map(Supplier::get).filter(item -> new ItemStack(item).has(DataComponents.FOOD) && item != ModItems.DUSKBELL.get()).toList();
        helper.assertValueEqual(dishes.size(), 12, "dishes");
        for (Item dish : dishes) {
            helper.assertTrue(Arrays.stream(GuestType.values()).anyMatch(type -> type.likes(new ItemStack(dish))), "nobody likes " + dish);
        }
        for (GuestType type : GuestType.values()) {
            ItemStack platter = new ItemStack(ModItems.MIDNIGHT_PLATTER.get());
            helper.assertTrue(type.likes(platter) && !type.hates(platter), type + " should like the midnight platter");
        }
        helper.succeed();
    }

    // ---- Helpers ----

    private static void sow(GameTestHelper helper, BlockPos pos, int age) {
        helper.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        helper.setBlock(pos, ModBlocks.DUSKBELLS.get().getStateForAge(age));
    }

    private static void plant(GameTestHelper helper, int age) {
        floor(helper);
        sow(helper, PLANT, age);
    }

    private static void at(GameTestHelper helper, long time, Runnable action) {
        ServerLevel level = helper.getLevel();
        long before = level.getOverworldClockTime();
        Game.setTime(level, time);
        level.updateSkyBrightness();
        action.run();
        Game.setTime(level, before);
        level.updateSkyBrightness();
    }

    /** Gives the plant many chances to grow, starting over whenever it is about to bloom. */
    private static int grownBy(GameTestHelper helper, int chances) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(PLANT);
        int grown = 0;
        for (int i = 0; i < chances; i++) {
            level.setBlock(pos, ModBlocks.DUSKBELLS.get().getStateForAge(0), Block.UPDATE_CLIENTS);
            level.getBlockState(pos).randomTick(level, pos, level.getRandom());
            grown += level.getBlockState(pos).getValue(DuskbellBlock.AGE);
        }
        return grown;
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockState state, ItemStack tool) {
        return Block.getDrops(state, helper.getLevel(), helper.absolutePos(PLANT), null, null, tool);
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }
}
