package hostsdelight.gametest;

import static hostsdelight.gametest.DinnerTests.ARENA;
import static hostsdelight.gametest.DinnerTests.floor;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Dynamic;
import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.Souvenirs;
import hostsdelight.registry.ModAttachments;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe;

/** The things that reach into the game differently on each mod loader, and that no whole dinner would notice. */
public class PlatformTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos SPOT = new BlockPos(10, 2, 10);

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void guestsDoNotDespawn(GameTestHelper helper) {
        floor(helper);
        // Not spawned by the helper, as that would keep it from despawning anyway.
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        zombie.moveTo(helper.absoluteVec(SPOT.getBottomCenter()));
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
        Mob zombie = helper.spawn(EntityType.ZOMBIE, SPOT);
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
        Piglin piglin = helper.spawnWithNoFreeWill(EntityType.PIGLIN, SPOT);
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT.east(3));
        GuestState.invited(BlockPos.ZERO, BlockPos.ZERO).applyTo(zombie);
        helper.assertFalse(StartAttacking.<Piglin>create(mob -> Optional.of(zombie)).tryStart(level, piglin, level.getGameTime()), "a guest should be left alone");
        GuestState.NONE.applyTo(zombie);
        helper.assertTrue(StartAttacking.<Piglin>create(mob -> Optional.of(zombie)).tryStart(level, piglin, level.getGameTime()), "anyone else is fair game");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = PLATFORM)
    public static void playersCannotDieTheirWayToASecondFeast(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertValueEqual(ModAttachments.LAST_WARDEN_FEAST.get(player), -1L, "last feast of a new player");
        ModAttachments.LAST_WARDEN_FEAST.set(player, 7L);
        ServerPlayer respawned = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        long lastFeast = ModAttachments.LAST_WARDEN_FEAST.get(respawned);
        player.server.getPlayerList().remove(respawned);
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
        var recipe = helper.getLevel().getRecipeManager().byKey(HostsDelight.id("cutting/wild_duskbells")).orElseThrow().value();
        var tool = ((CuttingBoardRecipe) recipe).getTool();
        helper.assertTrue(tool.test(new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.IRON_KNIFE.get())), "a knife should do");
        helper.assertFalse(tool.test(new ItemStack(Items.STICK)), "a stick should not");
        helper.succeed();
    }

    /** Worlds from Minecraft 1.20.1 write down items in another way, also those on a supper table. */
    @GameTest(template = ARENA, batch = PLATFORM)
    public static void platesFromMinecraft1_20KeepWhatIsOnThem(GameTestHelper helper) throws CommandSyntaxException {
        ItemStack arrows = fromMinecraft1_20(helper, "{id: 'minecraft:tipped_arrow', Count: 16b, tag: {CustomPotionEffects: [{Id: 16, Duration: 1200}]}}");
        helper.assertTrue(arrows.is(Items.TIPPED_ARROW) && arrows.getCount() == 16, "expected 16 arrows, found " + arrows);
        helper.assertTrue(arrows.get(DataComponents.POTION_CONTENTS).customEffects().getFirst().is(MobEffects.NIGHT_VISION), "the arrows should keep their effect");
        ItemStack meal = fromMinecraft1_20(helper, "{id: 'hostsdelight:leftover_hash', Count: 3b, tag: {'hostsdelight:silk_wrapped': 1b}}");
        helper.assertTrue(meal.is(ModItems.LEFTOVER_HASH.get()) && meal.getCount() == 3 && meal.getMaxStackSize() == 64, "expected 3 wrapped meals, found " + meal);
        helper.assertFalse(meal.has(DataComponents.CUSTOM_DATA), "nothing else should be left of the note");
        helper.succeed();
    }

    private static ItemStack fromMinecraft1_20(GameTestHelper helper, String dish) throws CommandSyntaxException {
        CompoundTag table = TagParser.parseTag("{id: 'hostsdelight:supper_table', x: 0, y: 0, z: 0, Dish: " + dish + "}");
        Dynamic<Tag> updated = DataFixers.getDataFixer().update(References.BLOCK_ENTITY, new Dynamic<>(NbtOps.INSTANCE, table), 3465,
                SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        helper.setBlock(SPOT, ModBlocks.SUPPER_TABLE.get());
        SupperTableBlockEntity entity = helper.getBlockEntity(SPOT);
        entity.loadWithComponents((CompoundTag) updated.getValue(), helper.getLevel().registryAccess());
        return entity.getDish();
    }

    /** Where the loader has data maps of its own, the reader for those that do not should still agree with them. */
    @GameTest(template = ARENA, batch = PLATFORM)
    public static void souvenirsAreReadTheSameWayEverywhere(GameTestHelper helper) {
        helper.assertValueEqual(Souvenirs.readAll(helper.getLevel().getServer()), Platform.INSTANCE.souvenirs(helper.getLevel().getServer()), "souvenirs");
        helper.succeed();
    }
}
