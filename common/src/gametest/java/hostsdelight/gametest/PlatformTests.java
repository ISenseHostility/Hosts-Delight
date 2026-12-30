package hostsdelight.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Dynamic;
import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.Souvenirs;
import hostsdelight.registry.ModAttachments;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModComponents;
import hostsdelight.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe;

import static hostsdelight.gametest.DinnerTests.ARENA;
import static hostsdelight.gametest.DinnerTests.floor;
import static hostsdelight.gametest.DinnerTests.table;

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

    /** Worlds from earlier versions write down items in another way, also those on a supper table. */
    @GameTest(template = ARENA, batch = PLATFORM)
    public static void platesFromEarlierVersionsKeepWhatIsOnThem(GameTestHelper helper) throws CommandSyntaxException {
        ItemStack arrows = fromEarlierVersion(helper, 3465, "{id: 'minecraft:tipped_arrow', Count: 16b, tag: {CustomPotionEffects: [{Id: 16, Duration: 1200}]}}");
        helper.assertTrue(arrows.is(Items.TIPPED_ARROW) && arrows.getCount() == 16, "expected 16 arrows, found " + arrows);
        helper.assertTrue(arrows.get(DataComponents.POTION_CONTENTS).customEffects().getFirst().is(MobEffects.NIGHT_VISION), "the arrows should keep their effect");
        ItemStack meal = fromEarlierVersion(helper, 3465, "{id: 'hostsdelight:leftover_hash', Count: 3b, tag: {'hostsdelight:silk_wrapped': 1b}}");
        helper.assertTrue(meal.is(ModItems.LEFTOVER_HASH.get()) && meal.getCount() == 3 && meal.getMaxStackSize() == 64, "expected 3 wrapped meals, found " + meal);
        helper.assertFalse(meal.has(DataComponents.CUSTOM_DATA), "nothing else should be left of the note");

        ItemStack bewitched = fromEarlierVersion(helper, 3955, """
                {id: 'hostsdelight:leftover_hash', count: 1, components: {
                    'hostsdelight:bewitched': {},
                    'minecraft:item_name': '{"translate":"item.hostsdelight.bewitched_dish","with":["Hash"]}',
                    'minecraft:food': {nutrition: 10, saturation: 14.0f, effects: [{effect: {id: 'minecraft:luck', duration: 1800}, probability: 1.0f}]}}}""");
        helper.assertTrue(bewitched.has(ModComponents.BEWITCHED.get()), "the dish should still be bewitched, found " + bewitched);
        helper.assertValueEqual(bewitched.getHoverName(), Component.translatable("item.hostsdelight.bewitched_dish", "Hash"), "name");
        boolean lucky = bewitched.get(DataComponents.CONSUMABLE).onConsumeEffects().stream().anyMatch(effect ->
                effect instanceof ApplyStatusEffectsConsumeEffect apply && apply.effects().stream().anyMatch(status -> status.is(MobEffects.LUCK)));
        helper.assertTrue(lucky, "the dish should still have the effect that the witch put in");
        helper.succeed();
    }

    private static ItemStack fromEarlierVersion(GameTestHelper helper, int version, String dish) throws CommandSyntaxException {
        CompoundTag table = TagParser.parseCompoundFully("{id: 'hostsdelight:supper_table', x: 0, y: 0, z: 0, Dish: " + dish + "}");
        Dynamic<Tag> updated = DataFixers.getDataFixer().update(References.BLOCK_ENTITY, new Dynamic<>(NbtOps.INSTANCE, table), version,
                SharedConstants.getCurrentVersion().dataVersion().version());
        helper.setBlock(SPOT, ModBlocks.SUPPER_TABLE.get());
        SupperTableBlockEntity entity = table(helper, SPOT);
        entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), (CompoundTag) updated.getValue()));
        return entity.getDish();
    }

    /** Where the loader has data maps of its own, the reader for those that do not should still agree with them. */
    @GameTest(template = ARENA, batch = PLATFORM)
    public static void souvenirsAreReadTheSameWayEverywhere(GameTestHelper helper) {
        helper.assertValueEqual(Souvenirs.readAll(helper.getLevel().getServer()), Platform.INSTANCE.souvenirs(helper.getLevel().getServer()), "souvenirs");
        helper.succeed();
    }
}
