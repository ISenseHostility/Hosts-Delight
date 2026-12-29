package hostsdelight.gametest;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.Souvenirs;
import hostsdelight.registry.ModAttachments;
import hostsdelight.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.phys.Vec3;
import vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe;

import static hostsdelight.gametest.DinnerTests.ARENA;
import static hostsdelight.gametest.DinnerTests.floor;

/** The things that reach into the game differently on each mod loader, and that no whole dinner would notice. */
public class PlatformTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos SPOT = new BlockPos(10, 2, 10);

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void guestsDoNotDespawn(GameTestHelper helper) {
        floor(helper);
        // Not spawned by the helper, as that would keep it from despawning anyway.
        Mob zombie = Game.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.EVENT);
        zombie.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(SPOT)));
        zombie.setNoActionTime(700);
        zombie.checkDespawn();
        helper.assertValueEqual(zombie.getNoActionTime(), 700, "idle time of a stranger");
        GuestState.invited(BlockPos.ZERO, BlockPos.ZERO).applyTo(zombie);
        zombie.checkDespawn();
        helper.assertValueEqual(zombie.getNoActionTime(), 0, "idle time of a guest");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void guestsDoNotTrampleCrops(GameTestHelper helper) {
        floor(helper);
        Mob zombie = helper.spawn(Game.ZOMBIE, SPOT);
        BlockPos farmland = SPOT.below();
        helper.setBlock(farmland, Blocks.FARMLAND);
        GuestState.invited(BlockPos.ZERO, BlockPos.ZERO).applyTo(zombie);
        jumpOn(helper, zombie, farmland);
        helper.assertBlockPresent(Blocks.FARMLAND, farmland);
        GuestState.NONE.applyTo(zombie);
        jumpOn(helper, zombie, farmland);
        helper.assertBlockPresent(Blocks.DIRT, farmland);
        helper.succeed();
    }

    private static void jumpOn(GameTestHelper helper, Mob mob, BlockPos pos) {
        Block block = helper.getBlockState(pos).getBlock();
        block.fallOn(helper.getLevel(), helper.getBlockState(pos), helper.absolutePos(pos), mob, 20.0F);
    }

    /** Piglins and other mobs with a brain choose their targets in another way than most. */
    @GameTest(template = ARENA, batch = PLATFORM)
    public static void mobsWithABrainKeepTheTruce(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Piglin piglin = helper.spawnWithNoFreeWill(Game.PIGLIN, SPOT);
        Mob zombie = helper.spawnWithNoFreeWill(Game.ZOMBIE, SPOT.east(3));
        GuestState.invited(BlockPos.ZERO, BlockPos.ZERO).applyTo(zombie);
        helper.assertFalse(StartAttacking.<Piglin>create((inLevel, mob) -> Optional.of(zombie)).tryStart(level, piglin, level.getGameTime()), "a guest should be left alone");
        GuestState.NONE.applyTo(zombie);
        helper.assertTrue(StartAttacking.<Piglin>create((inLevel, mob) -> Optional.of(zombie)).tryStart(level, piglin, level.getGameTime()), "anyone else is fair game");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void playersCannotDieTheirWayToASecondFeast(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertValueEqual(ModAttachments.LAST_WARDEN_FEAST.get(player), -1L, "last feast of a new player");
        ModAttachments.LAST_WARDEN_FEAST.set(player, 7L);
        ServerPlayer respawned = player.level().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        long lastFeast = ModAttachments.LAST_WARDEN_FEAST.get(respawned);
        player.level().getServer().getPlayerList().remove(respawned);
        helper.assertValueEqual(lastFeast, 7L, "last feast after dying");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void duskbellsMakeCompost(GameTestHelper helper) {
        for (Supplier<? extends Item> item : List.of(ModItems.DUSKBELL_SEEDS, ModItems.DUSKBELL, ModItems.WILD_DUSKBELLS)) {
            helper.setBlock(SPOT, Blocks.COMPOSTER);
            // The first item always counts, if it makes compost at all.
            ComposterBlock.insertItem(null, helper.getBlockState(SPOT), helper.getLevel(), new ItemStack(item.get()), helper.absolutePos(SPOT));
            helper.assertBlockProperty(SPOT, ComposterBlock.LEVEL, 1);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void wildDuskbellsAreCutWithKnives(GameTestHelper helper) {
        var recipe = helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, HostsDelight.id("cutting/wild_duskbells"))).orElseThrow().value();
        var tool = ((CuttingBoardRecipe) recipe).getTool();
        helper.assertTrue(tool.test(new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.IRON_KNIFE.get())), "a knife should do");
        helper.assertFalse(tool.test(new ItemStack(Items.STICK)), "a stick should not");
        helper.succeed();
    }

    /** Where the loader has data maps of its own, the reader for those that do not should still agree with them. */
    @GameTest(template = ARENA, batch = PLATFORM)
    public static void souvenirsAreReadTheSameWayEverywhere(GameTestHelper helper) {
        helper.assertValueEqual(Souvenirs.readAll(helper.getLevel().getServer()), Platform.INSTANCE.souvenirs(helper.getLevel().getServer()), "souvenirs");
        helper.succeed();
    }
}
