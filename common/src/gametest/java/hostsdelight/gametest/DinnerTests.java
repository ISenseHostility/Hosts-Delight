package hostsdelight.gametest;

import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.block.Wood;
import hostsdelight.guest.Dinners;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.GuestType;
import hostsdelight.guest.RingResult;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModItems;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import vectorwing.farmersdelight.common.crafting.CookingPotRecipe;

/** Plays out whole dinners on a small floor. Table in the middle, candelabra beside it, guests from the corner. */
public class DinnerTests {
    static final BlockPos TABLE = new BlockPos(10, 2, 10);
    static final BlockPos CHAIR = TABLE.south();
    static final BlockPos TABLE_2 = TABLE.east();
    static final BlockPos CHAIR_2 = CHAIR.east();
    static final BlockPos CANDLES = new BlockPos(10, 2, 7);
    static final BlockPos BELL = new BlockPos(12, 2, 7);
    static final BlockPos CORNER = new BlockPos(3, 2, 17);

    static final String ARENA = "hostsdelight:arena";
    private static final String LONG_WALK = "hostsdelight:long_walk";
    static final String NIGHT = "night", DAY = "day", QUARREL = "quarrel", FAR = "far";

    // From the candelabra to the far wall of the arena, so that guests hear the bell wherever they stroll, and no further: the
    // neighbouring tests have mobs of their own.
    static void night(ServerLevel level) {
        Game.setTime(level, 18000);
        HostsConfig.INVITE_RANGE.set(13);
        HostsConfig.MAX_GUESTS.set(8);
        HostsConfig.QUARREL_CHANCE.set(0.0);
    }

    @BeforeBatch(batch = NIGHT)
    public static void beforeNight(ServerLevel level) {
        night(level);
    }

    @BeforeBatch(batch = DAY)
    public static void beforeDay(ServerLevel level) {
        Game.setTime(level, 6000);
    }

    @BeforeBatch(batch = QUARREL)
    public static void beforeQuarrel(ServerLevel level) {
        night(level);
        HostsConfig.QUARREL_CHANCE.set(1.0);
    }

    @BeforeBatch(batch = FAR)
    public static void beforeFar(ServerLevel level) {
        night(level);
        HostsConfig.INVITE_RANGE.set(48);
    }

    // ---- The bell ----

    @GameTest(template = ARENA, batch = DAY)
    public static void bellIsRefusedByDay(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(ring(helper), RingResult.NOT_NIGHT, "bell by day");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void bellExplainsWhatIsMissing(GameTestHelper helper) {
        floor(helper);
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(ring(helper), RingResult.NO_CANDLES, "no candelabra");
            layTable(helper, ItemStack.EMPTY);
            helper.assertValueEqual(ring(helper), RingResult.NO_DISHES, "empty plate");
            table(helper, TABLE).setDish(new ItemStack(Items.COOKED_BEEF));
            helper.assertValueEqual(ring(helper), RingResult.NO_DISHES, "a dish nobody likes");
            table(helper, TABLE).setDish(new ItemStack(ModItems.LEFTOVER_HASH.get()));
            helper.assertValueEqual(ring(helper), RingResult.STARTED, "ready");
            helper.assertValueEqual(ring(helper), RingResult.ALREADY_SERVING, "second ring");
            helper.succeed();
        });
    }

    // ---- Guests and gifts ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1500)
    public static void zombieEatsThenTendsCrops(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        BlockPos crop = new BlockPos(16, 2, 12);
        helper.setBlock(crop.below(), Blocks.FARMLAND);
        helper.setBlock(crop, Blocks.WHEAT);
        Mob zombie = guest(helper, Game.ZOMBIE, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(crop).getValue(CropBlock.AGE) >= 1, "the zombie should have grown the wheat");
            helper.assertBlockPresent(Blocks.FARMLAND, crop.below());
            helper.assertTrue(table(helper, TABLE).getDish().is(Items.BOWL), "the empty bowl should be left on the table");
            helper.assertValueEqual(GuestState.of(zombie).phase(), GuestState.Phase.TENDING, "phase");
        });
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void zombieWithoutCropsLeavesAGiftAndGoes(GameTestHelper helper) {
        layTable(helper, new ItemStack(Items.RABBIT_STEW));
        Mob zombie = guest(helper, Game.HUSK, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack gift = table(helper, TABLE).getDish();
            helper.assertTrue(!gift.isEmpty() && !gift.is(Items.RABBIT_STEW) && !gift.is(Items.BOWL), "a gift should be on the plate, found " + gift);
            helper.assertItemEntityPresent(Items.BOWL, TABLE, 3.0);
            helper.assertFalse(GuestState.of(zombie).isActive(), "the guest should have gone home");
            helper.assertTrue(GuestState.of(zombie).calmUntil() > helper.getLevel().getGameTime(), "a fed guest should stay calm");
            helper.assertFalse(zombie.isPassenger(), "the guest should have stood up");
            helper.assertTrue(candelabra(helper).getDinner() == null, "the dinner should be over");
            helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, true);
        });
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void skeletonLeavesArrowsFlavouredByTheMeal(GameTestHelper helper) {
        ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
        stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffects(List.of(new SuspiciousStewEffects.Entry(MobEffects.WITHER, 160))));
        layTable(helper, stew);
        guest(helper, Game.SKELETON, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack arrows = table(helper, TABLE).getDish();
            helper.assertTrue(arrows.is(Items.TIPPED_ARROW) && arrows.getCount() == 8, "expected 8 tipped arrows, found " + arrows);
            var effect = arrows.get(DataComponents.POTION_CONTENTS).customEffects().getFirst();
            helper.assertTrue(effect.is(MobEffects.WITHER) && effect.getDuration() == 160, "expected 8 seconds of wither, found " + effect);
        });
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void theParchedEatsLikeASkeleton(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.MOONMILK_CHOWDER.get()));
        Mob parched = guest(helper, Game.mob("parched"), CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack arrows = table(helper, TABLE).getDish();
            helper.assertTrue(arrows.is(Items.TIPPED_ARROW) && arrows.getCount() == 8, "expected 8 tipped arrows, found " + arrows);
            helper.assertFalse(parched.isPassenger(), "the guest should have stood up");
        });
    }

    /** Only in Minecraft 26.4 and newer. Before that, there should not be anybody else at the table in its place. */
    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void theFrostbiteEatsLikeAZombie(GameTestHelper helper) {
        helper.assertTrue(GuestType.of(Game.mob("pig")) == null, "pigs should not come to dinner");
        if (!Game.hasMob("frostbite")) {
            helper.succeed();
            return;
        }
        layTable(helper, new ItemStack(Items.RABBIT_STEW));
        Mob frostbite = guest(helper, Game.mob("frostbite"), CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack gift = table(helper, TABLE).getDish();
            helper.assertTrue(!gift.isEmpty() && !gift.is(Items.RABBIT_STEW) && !gift.is(Items.BOWL), "a gift should be on the plate, found " + gift);
            helper.assertTrue(GuestState.of(frostbite).calmUntil() > helper.getLevel().getGameTime(), "a fed guest should stay calm");
        });
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void creeperLeavesABurpAndDoesNotExplode(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.GUNPOWDER_FIZZ.get()));
        Mob creeper = guest(helper, Game.CREEPER, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(table(helper, TABLE).getDish().is(ModItems.CONTAINED_BURP.get()), "expected a contained burp");
            helper.assertItemEntityPresent(Items.GLASS_BOTTLE, TABLE, 3.0);
            helper.assertTrue(creeper.isAlive(), "the creeper should be fine");
        });
    }

    @GameTest(template = LONG_WALK, batch = FAR, timeoutTicks = 1800)
    public static void guestsWalkInFromFarAway(GameTestHelper helper) {
        floor(helper, 47, 15);
        BlockPos table = new BlockPos(43, 2, 7);
        helper.setBlock(table, ModBlocks.SUPPER_TABLE.get());
        table(helper, table).setDish(new ItemStack(ModItems.MOONMILK_CHOWDER.get()));
        helper.setBlock(table.west(), ModBlocks.DINING_CHAIR.get().defaultBlockState().setValue(DiningChairBlock.FACING, Direction.EAST));
        BlockPos candles = table.north(2);
        helper.setBlock(candles, ModBlocks.CANDELABRA.get().defaultBlockState().setValue(CandelabraBlock.LIT, true));
        // A wall across most of the floor, so the way there is not a straight line.
        for (int z = 0; z < 13; z++) {
            for (int y = 2; y < 5; y++) {
                helper.setBlock(new BlockPos(24, y, z), Blocks.STONE);
            }
        }
        guest(helper, Game.SKELETON, new BlockPos(2, 2, 3));
        helper.runAfterDelay(5, () -> helper.assertValueEqual(
                Dinners.ring(helper.getLevel(), helper.absolutePos(candles.east()), helper.makeMockPlayer(GameType.SURVIVAL)), RingResult.STARTED, "bell"));
        helper.succeedWhen(() -> helper.assertTrue(table(helper, table).getDish().is(Items.TIPPED_ARROW), "the skeleton should have eaten"));
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 500)
    public static void guestsWalkAroundCandles(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        // Right in the way of someone who walks straight to the chair, and with an arm towards them: they can't jump over that.
        for (int z = 8; z <= 14; z++) {
            helper.setBlock(new BlockPos(7, 2, z), ModBlocks.CANDELABRA.get());
        }
        Mob zombie = guest(helper, Game.ZOMBIE, CHAIR.west(6));
        ringSoon(helper);
        helper.succeedWhen(() -> helper.assertValueEqual(GuestState.of(zombie).phase(), GuestState.Phase.SEATED, "phase"));
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 400)
    public static void mobsThatCannotReachTheTableStayHome(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int y = 0; y < 3; y++) {
                helper.setBlock(CORNER.relative(side).above(y), Blocks.STONE);
            }
        }
        Mob zombie = guest(helper, Game.ZOMBIE, CORNER);
        ringSoon(helper);
        helper.runAfterDelay(300, () -> {
            helper.assertFalse(GuestState.of(zombie).isActive(), "a walled-in zombie should not be invited");
            helper.succeed();
        });
    }

    // ---- The truce ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 600)
    public static void truceStopsMobsUntilTheHostStrikes(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = helper.makeMockPlayer(GameType.SURVIVAL);
        host.snapTo(helper.absoluteVec(new Vec3(8.5, 2, 9.5)));
        Mob guest = guest(helper, Game.ZOMBIE, CORNER);
        Mob bystander = helper.spawnWithNoFreeWill(Game.SPIDER, new BlockPos(5, 2, 10));
        ringSoon(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(guest).phase(), GuestState.Phase.SEATED, "phase"))
                .thenExecute(() -> {
                    helper.assertTrue(guest.isPassenger(), "a seated guest should be on its chair");
                    guest.setTarget(host);
                    helper.assertTrue(guest.getTarget() == null, "guests must not target the host");
                    bystander.setTarget(host);
                    helper.assertTrue(bystander.getTarget() == null, "no mob may target anyone inside the candlelight");
                    guest.hurt(helper.getLevel().damageSources().playerAttack(host), 1.0F);
                    helper.assertTrue(guest.getTarget() == host, "a struck guest should turn on the host");
                    helper.assertFalse(GuestState.of(guest).isActive() || guest.isPassenger(), "a struck guest should leave the table");
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false);
                    bystander.setTarget(host);
                    helper.assertTrue(bystander.getTarget() == host, "the truce should be over for everyone");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 800)
    public static void boneBrothInsultsSkeletons(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.MOONMILK_CHOWDER.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.BONE_BROTH.get()));
        Mob skeleton = guest(helper, Game.SKELETON, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false);
            helper.assertTrue(table(helper, TABLE).getDish().is(ModItems.MOONMILK_CHOWDER.get()), "the skeleton should not have eaten");
            helper.assertFalse(GuestState.of(skeleton).isActive(), "the skeleton should be off the guest list");
        });
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 800)
    public static void takingAGuestsPlateBreaksTheTruce(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Mob guest = guest(helper, Game.ZOMBIE, CORNER);
        ringSoon(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(guest).phase(), GuestState.Phase.SEATED, "phase"))
                .thenExecute(() -> table(helper, TABLE).takeDish())
                .thenWaitUntil(() -> helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false))
                .thenExecute(() -> helper.assertTrue(candelabra(helper).getDinner() == null, "the dinner should be over"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 300)
    public static void catsKeepCreepersAway(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.BLAZING_CHILI.get()));
        helper.spawnWithNoFreeWill(Game.CAT, new BlockPos(12, 2, 11));
        Mob creeper = guest(helper, Game.CREEPER, CORNER);
        ringSoon(helper);
        helper.runAfterDelay(200, () -> {
            helper.assertFalse(GuestState.of(creeper).isActive(), "the creeper should be too scared to come");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = QUARREL, timeoutTicks = 1500)
    public static void quarrelsCanDropAMusicDisc(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.MOONMILK_CHOWDER.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(ModItems.BLAZING_CHILI.get()));
        helper.setBlock(CHAIR_2, chairFacing(Direction.NORTH));
        Mob skeleton = guest(helper, Game.SKELETON, CORNER);
        Mob creeper = guest(helper, Game.CREEPER, new BlockPos(17, 2, 17));
        ringSoon(helper);
        helper.succeedWhen(() -> {
            helper.assertFalse(creeper.isAlive(), "the skeleton should have won");
            boolean disc = helper.getEntities(Game.ITEM).stream().anyMatch(item -> item.getItem().is(ItemTags.CREEPER_DROP_MUSIC_DISCS));
            helper.assertTrue(disc, "the creeper should have dropped a music disc");
            helper.assertTrue(table(helper, TABLE).getDish().is(Items.TIPPED_ARROW), "the skeleton should go back to its meal");
            helper.assertTrue(skeleton.isAlive(), "the skeleton should be fine");
        });
    }

    // ---- Candles, saving and blocks ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 600)
    public static void burntDownCandlesEndDinnerAndCanBeReplaced(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Mob guest = guest(helper, Game.ZOMBIE, CORNER);
        ringSoon(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(GuestState.of(guest).isDining(), "the zombie should accept"))
                .thenExecute(() -> candelabra(helper).setBurnt(HostsConfig.CANDLE_SECONDS.get() * 20 - 2))
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false);
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.CANDLES, false);
                    helper.assertFalse(GuestState.of(guest).isActive(), "the truce should be over");
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    use(helper, player, new ItemStack(Items.FLINT_AND_STEEL), CANDLES);
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false);
                    use(helper, player, new ItemStack(Game.item("red_candle")), CANDLES);
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.CANDLES, true);
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "one candle should be used up");
                    use(helper, player, new ItemStack(Items.FLINT_AND_STEEL), CANDLES);
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, true);
                })
                .thenIdle(5)
                .thenExecute(() -> helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, true))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 600)
    public static void breakingTheCandelabraEndsDinnerWithoutDuplicatingIt(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Mob guest = guest(helper, Game.ZOMBIE, CORNER);
        ringSoon(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(GuestState.of(guest).isDining(), "the zombie should accept"))
                .thenExecute(() -> helper.getLevel().destroyBlock(helper.absolutePos(CANDLES), true))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, CANDLES);
                    helper.assertItemEntityCountIs(ModItems.CANDELABRA.get(), CANDLES, 3.0, 1);
                    helper.assertFalse(GuestState.of(guest).isActive(), "the truce should be over");
                })
                .thenSucceed();
    }

    /** Swaps in freshly loaded copies of the candelabra and the guest, as reloading the chunk would. */
    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1500)
    public static void dinnerSurvivesAReload(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Mob guest = guest(helper, Game.ZOMBIE, CORNER);
        ringSoon(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(guest).phase(), GuestState.Phase.SEATED, "phase"))
                .thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    BlockPos pos = helper.absolutePos(CANDLES);
                    CompoundTag savedCandles = candelabra(helper).saveWithFullMetadata(level.registryAccess());
                    var seat = guest.getVehicle();
                    var savedSeat = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                    helper.assertTrue(seat.save(savedSeat), "the seat should be saved along with its guest");
                    guest.discard();
                    seat.discard();
                    level.removeBlockEntity(pos);
                    level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), savedCandles, level.registryAccess()));
                    level.tryAddFreshEntityWithPassengers(Game.loadEntity(level, savedSeat.buildResult()));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(candelabra(helper).getDinner() != null, "the dinner should resume");
                    Mob loaded = helper.findOneEntity(Game.ZOMBIE);
                    helper.assertValueEqual(GuestState.of(loaded).phase(), GuestState.Phase.SEATED, "phase after reload");
                    helper.assertValueEqual(candelabra(helper).getDinner().guestCount(), 1, "guests after reload");
                })
                .thenWaitUntil(() -> helper.assertFalse(table(helper, TABLE).getDish().is(ModItems.LEFTOVER_HASH.get()), "the guest should finish its meal"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void tableHoldsOneDishAndDropsItWhenBroken(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(TABLE.above(), ModBlocks.CANDELABRA.get());
        use(helper, player, new ItemStack(Items.APPLE, 3), TABLE);
        helper.assertTrue(table(helper, TABLE).getDish().isEmpty(), "there is no room for a plate under a candelabra");
        helper.setBlock(TABLE.above(), Blocks.AIR);
        use(helper, player, new ItemStack(Items.APPLE, 3), TABLE);
        helper.assertTrue(table(helper, TABLE).getDish().is(Items.APPLE) && player.getMainHandItem().getCount() == 2, "one apple should move to the plate");
        use(helper, player, new ItemStack(Items.BREAD), TABLE);
        helper.assertTrue(table(helper, TABLE).getDish().is(Items.APPLE), "a full plate should not be replaced");
        use(helper, player, ItemStack.EMPTY, TABLE);
        helper.assertTrue(player.getMainHandItem().is(Items.APPLE) && table(helper, TABLE).getDish().isEmpty(), "an empty hand should take the dish back");
        use(helper, player, new ItemStack(Items.BREAD), TABLE);
        helper.getLevel().destroyBlock(helper.absolutePos(TABLE), true);
        helper.assertItemEntityCountIs(Items.BREAD, TABLE, 2.0, 1);
        helper.assertItemEntityPresent(ModItems.SUPPER_TABLES.get(Wood.OAK).get(), TABLE, 2.0);
        helper.succeed();
    }

    /** A whole dinner that nobody serves or clears by hand. */
    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void hoppersServeDinnerAndTakeTheGift(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        HopperBlockEntity below = hopper(helper, TABLE.below(), Direction.DOWN);
        HopperBlockEntity side = hopper(helper, TABLE.west(), Direction.EAST);
        side.setItem(0, new ItemStack(Items.STONE));
        side.setItem(1, new ItemStack(ModItems.MOONMILK_CHOWDER.get(), 2));
        guest(helper, Game.SKELETON, CORNER);
        // Long enough for the hopper below to take the dish, if it could
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(table(helper, TABLE).getDish().is(ModItems.MOONMILK_CHOWDER.get()), "the hopper should serve one dish, and the other should leave it alone");
            helper.assertValueEqual(table(helper, TABLE).getDish().getCount(), 1, "dishes on the plate");
            helper.assertTrue(side.getItem(0).is(Items.STONE) && side.getItem(1).getCount() == 1, "stones are not served, and neither is a second dish");
            helper.assertValueEqual(ring(helper), RingResult.STARTED, "bell");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(below.getItem(0).is(Items.TIPPED_ARROW) && below.getItem(0).getCount() == 8, "waiting for 8 arrows, found " + below.getItem(0));
            helper.assertTrue(table(helper, TABLE).getDish().is(ModItems.MOONMILK_CHOWDER.get()) && side.getItem(1).isEmpty(), "the next dish should be served after that");
            helper.assertValueEqual(below.countItem(ModItems.MOONMILK_CHOWDER.get()), 0, "dishes taken from the table");
        });
    }

    private static HopperBlockEntity hopper(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        return helper.getBlockEntity(pos, HopperBlockEntity.class);
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void nothingIsServedUnderACandelabra(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        helper.setBlock(TABLE.above(), ModBlocks.CANDELABRA.get());
        HopperBlockEntity side = hopper(helper, TABLE.west(), Direction.EAST);
        side.setItem(0, new ItemStack(Items.APPLE));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(table(helper, TABLE).getDish().isEmpty() && side.getItem(0).is(Items.APPLE), "there is no room for a plate under a candelabra");
            helper.setBlock(TABLE.above(), Blocks.AIR);
            helper.succeedWhen(() -> helper.assertTrue(table(helper, TABLE).getDish().is(Items.APPLE), "but there is once it is gone"));
        });
    }

    /** Not full, or it would not even try. */
    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 200)
    public static void hoppersWithoutRoomLeaveTheGift(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        HopperBlockEntity below = hopper(helper, TABLE.below(), Direction.DOWN);
        for (int slot = 0; slot < 5; slot++) {
            below.setItem(slot, new ItemStack(Items.STONE, 10));
        }
        SupperTableBlockEntity table = table(helper, TABLE);
        table.leaveGift(new ItemStack(Items.CARROT, 5));
        helper.startSequence()
                .thenExecuteAfter(40, () -> helper.assertValueEqual(table.getDish().getCount(), 5, "carrots of a bigger gift"))
                .thenExecute(() -> table.leaveGift(new ItemStack(Items.CARROT)))
                .thenExecuteAfter(40, () -> helper.assertValueEqual(table.getDish().getCount(), 1, "carrots of a small gift"))
                .thenExecute(() -> below.setItem(0, new ItemStack(Items.CARROT, 3)))
                .thenWaitUntil(() -> helper.assertTrue(table.getDish().isEmpty() && below.getItem(0).getCount() == 4, "it should be taken once there is room"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void droppersServeToo(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        helper.setBlock(TABLE.west(), Blocks.DROPPER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dropper = helper.getBlockEntity(TABLE.west(), DispenserBlockEntity.class);
        dropper.setItem(0, new ItemStack(Items.APPLE, 2));
        helper.setBlock(TABLE.west(2), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> helper.assertTrue(table(helper, TABLE).getDish().is(Items.APPLE) && table(helper, TABLE).getDish().getCount() == 1
                && !table(helper, TABLE).hasGift() && dropper.getItem(0).getCount() == 1, "one apple should be served"));
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 200)
    public static void comparatorsTellAGiftFromADish(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        BlockPos pos = TABLE.west();
        helper.setBlock(pos, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST));
        ComparatorBlockEntity comparator = helper.getBlockEntity(pos, ComparatorBlockEntity.class);
        SupperTableBlockEntity table = table(helper, TABLE);
        helper.startSequence()
                .thenExecuteAfter(10, () -> helper.assertValueEqual(comparator.getOutputSignal(), 0, "signal of an empty plate"))
                .thenExecute(() -> table.setDish(new ItemStack(Items.APPLE)))
                .thenExecuteAfter(10, () -> helper.assertValueEqual(comparator.getOutputSignal(), 7, "signal of a dish"))
                .thenExecute(() -> table.leaveGift(new ItemStack(Items.CARROT, 5)))
                .thenExecuteAfter(10, () -> helper.assertValueEqual(comparator.getOutputSignal(), 15, "signal of a gift"))
                .thenExecute(table::takeDish)
                .thenExecuteAfter(10, () -> helper.assertValueEqual(comparator.getOutputSignal(), 0, "signal of a plate that was cleared"))
                .thenSucceed();
    }

    /** Pipes may take things only to try, and put them back. And a gift is still a gift after a visit to the title screen. */
    @GameTest(template = ARENA, batch = NIGHT)
    public static void giftsStayGiftsUntilSomeoneTakesThem(GameTestHelper helper) {
        layTable(helper, new ItemStack(Items.CARROT));
        SupperTableBlockEntity table = table(helper, TABLE);
        helper.assertFalse(table.hasGift() || table.canTakeItemThroughFace(0, table.getDish(), Direction.DOWN), "a dish is not a gift");
        table.leaveGift(new ItemStack(Items.CARROT, 5));
        helper.assertTrue(table.canTakeItemThroughFace(0, table.getDish(), Direction.DOWN), "a gift can be taken");
        helper.assertFalse(table.canPlaceItem(0, new ItemStack(Items.CARROT)), "nothing can be added to a gift");
        ItemStack taken = table.removeItem(0, 2);
        helper.assertTrue(taken.getCount() == 2 && table.getDish().getCount() == 3 && table.hasGift(), "what is left of a gift is still one");
        // How hoppers of the game take back what they took
        ItemStack seen = table.getItem(0);
        table.removeItem(0, 1);
        seen.setCount(3);
        helper.assertTrue(table.getDish().getCount() == 3 && table.hasGift(), "a hopper should be able to put back a part of a gift");
        seen.setCount(1);
        table.removeItem(0, 1);
        seen.setCount(1);
        table.setItem(0, seen);
        helper.assertTrue(table.getDish().getCount() == 1 && table.hasGift(), "and the last of it");
        table.leaveGift(new ItemStack(Items.CARROT, 3));
        table.setItem(0, ItemStack.EMPTY);
        table.setItem(0, new ItemStack(Items.CARROT, 3));
        helper.assertTrue(table.hasGift(), "a gift that is put back is still one");

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        SupperTableBlockEntity loaded = new SupperTableBlockEntity(table.getBlockPos(), table.getBlockState());
        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, table.saveWithoutMetadata(registries)));
        helper.assertTrue(loaded.hasGift() && loaded.getDish().getCount() == 3, "a gift should be saved as one");

        table.takeDish();
        helper.runAfterDelay(2, () -> {
            table.setItem(0, new ItemStack(Items.CARROT));
            helper.assertFalse(table.hasGift(), "a carrot that is served later is a dish");
            helper.succeed();
        });
    }

    /** What the players see has to follow, also when the plate becomes empty. */
    @GameTest(template = ARENA, batch = NIGHT)
    public static void playersSeeThePlateBeingEmptied(GameTestHelper helper) {
        layTable(helper, new ItemStack(Items.APPLE));
        SupperTableBlockEntity table = table(helper, TABLE);
        SupperTableBlockEntity seen = new SupperTableBlockEntity(table.getBlockPos(), table.getBlockState());
        receive(helper, seen, table.getUpdatePacket());
        helper.assertTrue(seen.getDish().is(Items.APPLE), "players should see the apple");
        table.takeDish();
        receive(helper, seen, table.getUpdatePacket());
        helper.assertTrue(seen.getDish().isEmpty(), "players should see it being taken, but still see " + seen.getDish());
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void burpClearsACubeAndDropsEverything(GameTestHelper helper) {
        floor(helper);
        for (BlockPos pos : BlockPos.betweenClosed(5, 2, 5, 9, 6, 9)) {
            helper.setBlock(pos.immutable(), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(6, 3, 6), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(8, 3, 6), Blocks.CHEST);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack burps = new ItemStack(ModItems.CONTAINED_BURP.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, burps);
        BlockPos face = new BlockPos(7, 4, 5);
        BlockPos clicked = helper.absolutePos(face);
        burps.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, burps, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false)));
        player.level().getServer().getPlayerList().remove(player);

        int cobble = helper.getEntities(Game.ITEM).stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.COBBLESTONE)).mapToInt(ItemStack::getCount).sum();
        helper.assertValueEqual(cobble, 25, "cobblestone dropped");
        helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(6, 3, 6));
        helper.assertBlockPresent(Blocks.CHEST, new BlockPos(8, 3, 6));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(7, 4, 7));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(7, 4, 8));
        helper.assertValueEqual(burps.getCount(), 1, "burps left");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void everythingHasARecipe(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess();
        for (String id : List.of("supper_table", "dining_chair", "candelabra", "dinner_bell",
                "cooking/leftover_hash", "cooking/moonmilk_chowder", "cooking/blazing_chili", "cooking/gunpowder_fizz",
                "guestbook", "cooking/sticky_bun", "cooking/chorus_compote", "cooking/swamp_gumbo", "cooking/lullaby_tea",
                "cooking/duskbell_risotto", "cooking/candied_duskbells", "cooking/mulled_duskbell", "cooking/nightcap", "cooking/ember_toddy",
                "cooking/pumpkin_steamer", "cooking/midnight_platter")) {
            var recipe = recipes.byKey(ResourceKey.create(Registries.RECIPE, HostsDelight.id(id))).orElseThrow(() -> helper.assertionException("no recipe " + id));
            var shown = recipe.value().display().getFirst().result().resolveForFirstStack(SlotDisplayContext.fromLevel(helper.getLevel()));
            helper.assertFalse(shown.isEmpty(), "empty result for " + id);
            recipe.value().placementInfo().ingredients().forEach(ingredient ->
                    helper.assertTrue(ingredient.items().findAny().isPresent(), "an ingredient of " + id + " matches nothing"));
            if (recipe.value() instanceof CookingPotRecipe cooking) {
                helper.assertTrue(ItemStack.isSameItem(PipeTests.servedIn(cooking), Platform.INSTANCE.craftingRemainder(shown)), id + " is served in " + PipeTests.servedIn(cooking));
            }
        }
        helper.succeed();
    }

    /** Some mods, and NeoForge itself, send recipes to players. One that can't be sent would keep everyone from joining. */
    @GameTest(template = ARENA, batch = NIGHT)
    public static void everyRecipeCanBeSent(GameTestHelper helper) {
        int sent = 0;
        for (RecipeHolder<?> recipe : helper.getLevel().recipeAccess().getRecipes()) {
            if (recipe.id().identifier().getNamespace().equals(HostsDelight.MOD_ID)) {
                RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
                RecipeHolder.STREAM_CODEC.encode(buffer, recipe);
                helper.assertValueEqual(RecipeHolder.STREAM_CODEC.decode(buffer).id(), recipe.id(), "recipe");
                sent++;
            }
        }
        helper.assertTrue(sent > 20, "only " + sent + " recipes");
        helper.succeed();
    }

    // ---- Helpers ----

    static void floor(GameTestHelper helper) {
        floor(helper, 21, 21);
    }

    static void floor(GameTestHelper helper, int sizeX, int sizeZ) {
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.SMOOTH_STONE);
            }
        }
    }

    static BlockState chairFacing(Direction direction) {
        return ModBlocks.DINING_CHAIR.get().defaultBlockState().setValue(DiningChairBlock.FACING, direction);
    }

    static void layTable(GameTestHelper helper, ItemStack dish) {
        floor(helper);
        helper.setBlock(TABLE, ModBlocks.SUPPER_TABLE.get());
        helper.setBlock(CHAIR, chairFacing(Direction.NORTH));
        helper.setBlock(CANDLES, ModBlocks.CANDELABRA.get().defaultBlockState().setValue(CandelabraBlock.LIT, true));
        helper.setBlock(BELL, ModBlocks.DINNER_BELL.get());
        table(helper, TABLE).setDish(dish);
    }

    /** Light is worked out on another thread, and this server ticks as fast as it can: no number of ticks is sure to be enough. */
    static void waitForLight(GameTestHelper helper, int size) {
        ThreadedLevelLightEngine light = helper.getLevel().getChunkSource().getLightEngine();
        CompletableFuture<?> done = CompletableFuture.allOf(ChunkPos.rangeClosed(
                        ChunkPos.containing(helper.absolutePos(BlockPos.ZERO)), ChunkPos.containing(helper.absolutePos(new BlockPos(size, 0, size))))
                .map(chunk -> light.waitForPendingTasks(chunk.x(), chunk.z())).toArray(CompletableFuture[]::new));
        while (!done.isDone()) {
            light.tryScheduleUpdate();
            Thread.yield();
        }
    }

    static Mob guest(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos pos) {
        return helper.spawn(type, pos);
    }

    static RingResult ring(GameTestHelper helper) {
        return ring(helper, helper.makeMockPlayer(GameType.SURVIVAL));
    }

    static RingResult ring(GameTestHelper helper, Player host) {
        return Dinners.ring(helper.getLevel(), helper.absolutePos(BELL), host);
    }

    static void ringSoon(GameTestHelper helper) {
        ringSoon(helper, helper.makeMockPlayer(GameType.SURVIVAL));
    }

    static void ringSoon(GameTestHelper helper, Player host) {
        helper.runAfterDelay(5, () -> helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "bell"));
    }

    static void use(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.useBlock(pos, player);
    }

    /** Whether a host has this part of one of our advancements. */
    static boolean achieved(ServerPlayer host, String advancement, String criterion) {
        AdvancementHolder holder = host.level().getServer().getAdvancements().get(HostsDelight.id("host/" + advancement));
        return holder != null && host.getAdvancements().getOrStartProgress(holder).getCriterion(criterion).isDone();
    }

    static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    /** Does what the game does with this packet on the side of the players. */
    private static void receive(GameTestHelper helper, BlockEntity seen, ClientboundBlockEntityDataPacket packet) {
        if (!packet.getTag().isEmpty()) {
            seen.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), packet.getTag()));
        }
    }

    static SupperTableBlockEntity table(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, SupperTableBlockEntity.class);
    }

    static CandelabraBlockEntity candelabra(GameTestHelper helper) {
        return helper.getBlockEntity(CANDLES, CandelabraBlockEntity.class);
    }
}
