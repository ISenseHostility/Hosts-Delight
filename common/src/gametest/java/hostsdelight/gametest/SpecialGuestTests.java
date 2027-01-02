package hostsdelight.gametest;

import hostsdelight.Platform;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.SupperTableBlock;
import hostsdelight.compat.Renamed;
import hostsdelight.compat.Vanilla;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.GuestType;
import hostsdelight.guest.RingResult;
import hostsdelight.guest.Souvenirs;
import hostsdelight.guest.WardenFeast;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModComponents;
import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModTags;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import static hostsdelight.gametest.DinnerTests.*;

/** The spider, enderman, witch, phantom and Warden, and the gifts only they bring. */
public class SpecialGuestTests {
    private static final String WARDEN = "warden";
    private static final List<Item> FEAST = List.of(
            vectorwing.farmersdelight.common.registry.ModItems.BEEF_STEW.get(), vectorwing.farmersdelight.common.registry.ModItems.FRIED_RICE.get(),
            vectorwing.farmersdelight.common.registry.ModItems.VEGETABLE_SOUP.get(), ModItems.BLAZING_CHILI.get(), Items.RABBIT_STEW);

    @BeforeBatch(batch = WARDEN)
    public static void beforeWarden(ServerLevel level) {
        night(level);
    }

    // ---- Tastes ----

    @GameTest(template = ARENA, batch = NIGHT)
    public static void everyGuestHasTastesAndEveryTagLoads(GameTestHelper helper) {
        List<ItemStack> items = BuiltInRegistries.ITEM.stream().map(ItemStack::new).toList();
        for (GuestType type : GuestType.values()) {
            helper.assertTrue(items.stream().anyMatch(type::likes), type + " should like something");
            helper.assertTrue(items.stream().anyMatch(type::hates), type + " should hate something");
            helper.assertTrue(items.stream().noneMatch(stack -> type.likes(stack) && type.hates(stack)), type + " cannot like and hate the same dish");
            helper.assertTrue(items.stream().filter(type::likes).allMatch(stack -> stack.has(DataComponents.FOOD) || stack.is(ModTags.SERVABLE)),
                    type + " likes something that cannot be put on a plate");
        }
        helper.assertTrue(items.stream().filter(stack -> stack.is(ModTags.WARDEN_FEAST)).count() >= WardenFeast.DISHES, "enough meals for a Warden");
        helper.assertTrue(BuiltInRegistries.MOB_EFFECT.get(ModTags.WITCH_SEASONINGS).orElseThrow().size() == 15, "all witch seasonings should load");
        helper.succeed();
    }

    // ---- Spider ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void spiderLeavesSilkWraps(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.STICKY_BUN.get()));
        Mob spider = guest(helper, Game.SPIDER, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack gift = table(helper, TABLE).getDish();
            helper.assertTrue(gift.is(ModItems.SILK_WRAP.get()) && gift.getCount() >= 2 && gift.getCount() <= 4, "expected 2 to 4 silk wraps, found " + gift);
            helper.assertFalse(spider.isPassenger(), "the spider should have stood up");
        });
    }

    @GameTest(template = ARENA, batch = NIGHT)
    public static void silkWrapMakesMealsStack(GameTestHelper helper) {
        ItemStack wrap = new ItemStack(ModItems.SILK_WRAP.get());
        ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
        ItemStack wrapped = craft(helper, wrap, stew, stew, stew);
        helper.assertTrue(wrapped.is(Items.MUSHROOM_STEW) && wrapped.getCount() == 3 && wrapped.getMaxStackSize() == 64, "expected 3 stackable stews, found " + wrapped);

        CraftingInput input = input(wrap, stew, stew, stew);
        recipe(helper, input).orElseThrow().value().getRemainingItems(input).forEach(left ->
                helper.assertTrue(left.isEmpty(), "wrapping must not hand out bowls as well"));

        helper.assertTrue(craft(helper, wrap, stew, new ItemStack(Items.RABBIT_STEW)).isEmpty(), "two kinds of meal cannot share a wrap");
        helper.assertTrue(craft(helper, wrap, wrap, stew).isEmpty(), "one wrap at a time");
        helper.assertTrue(craft(helper, wrap).isEmpty(), "a wrap alone makes nothing");
        helper.assertTrue(craft(helper, wrap, wrapped.copyWithCount(1)).isEmpty(), "a wrapped meal cannot be wrapped again");
        helper.assertTrue(craft(helper, wrap, new ItemStack(Items.BREAD)).isEmpty(), "bread already stacks");

        for (ItemStack meal : List.of(wrapped, craft(helper, wrap, new ItemStack(ModItems.SWAMP_GUMBO.get()), new ItemStack(ModItems.SWAMP_GUMBO.get())))) {
            ServerPlayer player = guestOfHonour(helper);
            player.setGameMode(GameType.SURVIVAL);
            int before = meal.getCount();
            ItemStack left = meal.finishUsingItem(helper.getLevel(), player);
            helper.assertValueEqual(left.getCount(), before - 1, "meals left");
            helper.assertValueEqual(player.getInventory().countItem(Items.BOWL), 1, "bowls handed back from " + left);
            leave(player);
        }
        helper.succeed();
    }

    // ---- Enderman ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void endermanBringsSomethingFromABiomeTheHostHasNotSeen(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.CHORUS_COMPOTE.get()));
        ServerPlayer host = guestOfHonour(helper);
        var advancement = host.level().getServer().getAdvancements().get(Identifier.withDefaultNamespace("adventure/adventuring_time"));
        advancement.value().criteria().keySet().stream().filter(biome -> !biome.equals("minecraft:mushroom_fields"))
                .forEach(biome -> host.getAdvancements().award(advancement, biome));
        var all = Platform.INSTANCE.souvenirs(host.level().getServer());
        helper.assertValueEqual(all.keySet().size(), advancement.value().criteria().size(), "biomes with souvenirs");
        Set<ResourceKey<Biome>> unseen = Souvenirs.unseenBy(host, all.keySet());
        helper.assertValueEqual(unseen, Set.of(Biomes.MUSHROOM_FIELDS), "unseen biomes");

        Mob enderman = guest(helper, Game.ENDERMAN, CORNER);
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(enderman).phase(), GuestState.Phase.SEATED, "phase"))
                .thenExecute(() -> enderman.setTarget(host))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(enderman.getTarget() == null, "an enderman at the table may be looked at");
                    helper.assertFalse(Vanilla.isStaring(enderman), "and should not gape at anyone");
                })
                .thenWaitUntil(() -> {
                    ItemStack gift = table(helper, TABLE).getDish();
                    helper.assertTrue(gift.getCount() == 8 && all.get(Biomes.MUSHROOM_FIELDS).items().contains(gift.typeHolder()), "expected 8 blocks from the mushroom fields, found " + gift);
                    helper.assertItemEntityPresent(Items.BOWL, TABLE, 3.0);
                })
                .thenExecute(() -> leave(host))
                .thenSucceed();
    }

    // ---- Witch ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void witchSeasonsAnotherDish(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.SWAMP_GUMBO.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(ModItems.LEFTOVER_HASH.get()));
        guest(helper, Game.WITCH, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack dish = table(helper, TABLE_2).getDish();
            helper.assertTrue(dish.is(ModItems.LEFTOVER_HASH.get()) && dish.has(ModComponents.BEWITCHED.get()), "the other dish should be bewitched, found " + dish);
            FoodProperties plain = new ItemStack(ModItems.LEFTOVER_HASH.get()).get(DataComponents.FOOD);
            FoodProperties seasoned = dish.get(DataComponents.FOOD);
            List<ConsumeEffect> plainEffects = new ItemStack(ModItems.LEFTOVER_HASH.get()).get(DataComponents.CONSUMABLE).onConsumeEffects(), effects = dish.get(DataComponents.CONSUMABLE).onConsumeEffects();
            helper.assertTrue(effects.size() == plainEffects.size() + 1 && seasoned.equals(plain), "exactly one effect should be added");
            helper.assertTrue(table(helper, TABLE).getDish().is(Items.BOWL), "the witch's bowl should be left on her plate");

            MobEffectInstance effect = ((ApplyStatusEffectsConsumeEffect) effects.getLast()).effects().getLast();
            helper.assertTrue(effect.getEffect().is(ModTags.WITCH_SEASONINGS), "unexpected effect " + effect);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            dish.copy().finishUsingItem(helper.getLevel(), player);
            helper.assertTrue(Renamed.isInstant(effect.getEffect().value()) || player.hasEffect(effect.getEffect()), "eating it should give " + effect);
        });
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void witchWithNothingToSeasonLeavesAPotion(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.SWAMP_GUMBO.get()));
        guest(helper, Game.WITCH, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            ItemStack gift = table(helper, TABLE).getDish();
            helper.assertTrue(gift.is(Items.POTION) && gift.get(DataComponents.POTION_CONTENTS).customEffects().size() == 1, "expected a potion, found " + gift);
        });
    }

    // ---- Phantom ----

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200, skyAccess = true)
    public static void phantomFliesInAndTakesInsomniaAway(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LULLABY_TEA.get()));
        ServerPlayer host = guestOfHonour(helper);
        host.getStats().setValue(host, Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 100000);
        Mob phantom = phantom(helper);
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(phantom).phase(), GuestState.Phase.SEATED, "phase"))
                .thenExecute(() -> helper.assertTrue(phantom.isPassenger(), "the phantom should be on its chair"))
                .thenWaitUntil(() -> helper.assertTrue(table(helper, TABLE).getDish().is(Items.GLASS_BOTTLE), "the tea should be finished"))
                .thenExecute(() -> helper.assertTrue(host.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)) < 100, "the host should be as good as rested"))
                .thenWaitUntil(() -> helper.assertFalse(GuestState.of(phantom).isActive(), "the phantom should go home"))
                .thenExecute(() -> {
                    helper.assertTrue(phantom.getY() > helper.absolutePos(TABLE).getY() + 8, "the phantom should have flown up and away");
                    leave(host);
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 300, skyAccess = true)
    public static void phantomsStayAwayFromCoveredTables(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LULLABY_TEA.get()));
        helper.setBlock(CHAIR.above(5), Blocks.STONE);
        Mob phantom = phantom(helper);
        ringSoon(helper);
        helper.runAfterDelay(200, () -> {
            helper.assertFalse(GuestState.of(phantom).isActive(), "a phantom needs open sky above its chair");
            helper.succeed();
        });
    }

    // ---- Warm drinks ----

    @GameTest(template = ARENA, batch = NIGHT)
    public static void warmDrinksSuitPhantomsAndOneMore(GameTestHelper helper) {
        for (Item drink : List.of(ModItems.NIGHTCAP.get(), ModItems.EMBER_TODDY.get(), ModItems.PUMPKIN_STEAMER.get())) {
            ItemStack cup = new ItemStack(drink);
            helper.assertTrue(SupperTableBlock.isServable(cup), drink + " should fit on a table");
            helper.assertTrue(GuestType.PHANTOM.likes(cup), "phantoms should like " + drink);
            helper.assertTrue(GuestType.CREEPER.likes(cup) == (drink == ModItems.EMBER_TODDY.get()), "creepers should only like the toddy, not " + drink);
            helper.assertTrue(GuestType.SKELETON.likes(cup) == (drink == ModItems.PUMPKIN_STEAMER.get()), "skeletons should only like the steamer, not " + drink);
            helper.assertTrue(GuestType.ENDERMAN.hates(cup) == (drink == ModItems.PUMPKIN_STEAMER.get()), "endermen should only hate the steamer, not " + drink);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200, skyAccess = true)
    public static void phantomsComeForANightcap(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.NIGHTCAP.get()));
        phantom(helper);
        ringSoon(helper);
        helper.succeedWhen(() -> helper.assertTrue(table(helper, TABLE).getDish().is(Items.GLASS_BOTTLE), "the nightcap should be finished"));
    }

    @GameTest(template = ARENA, batch = NIGHT, timeoutTicks = 1200)
    public static void pumpkinSteamersInsultEndermen(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.CHORUS_COMPOTE.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(ModItems.PUMPKIN_STEAMER.get()));
        guest(helper, Game.ENDERMAN, CORNER);
        ringSoon(helper);
        helper.succeedWhen(() -> {
            helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false);
            helper.assertTrue(table(helper, TABLE).getDish().is(ModItems.CHORUS_COMPOTE.get()), "the enderman should not have eaten");
        });
    }

    // ---- Warden ----

    @GameTest(template = ARENA, batch = WARDEN, timeoutTicks = 2400)
    public static void wardenEatsAFeastAndLeavesTreasure(GameTestHelper helper) {
        layFeast(helper);
        ServerPlayer host = guestOfHonour(helper);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    ItemStack fifth = table(helper, feastTable(4)).takeDish();
                    helper.assertValueEqual(ring(helper, host), RingResult.NEEDS_FEAST, "four dishes");
                    table(helper, feastTable(4)).setDish(new ItemStack(FEAST.getFirst()));
                    helper.assertValueEqual(ring(helper, host), RingResult.NEEDS_FEAST, "the same dish twice");
                    table(helper, feastTable(4)).setDish(fifth);
                    helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "five dishes");
                })
                .thenWaitUntil(() -> helper.assertEntityPresent(Game.WARDEN))
                .thenExecute(() -> {
                    Warden warden = helper.findOneEntity(Game.WARDEN);
                    helper.assertTrue(warden.hasPose(Pose.EMERGING), "the Warden should climb out of the ground");
                    helper.assertFalse(warden.getBlockStateOn().is(ModBlocks.SUPPER_TABLE.get()), "but not through the table");
                })
                .thenWaitUntil(() -> helper.assertTrue(candelabra(helper).getDinner() == null, "the feast should end"))
                .thenExecute(() -> {
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, true);
                    List<ItemStack> left = new java.util.ArrayList<>(helper.getEntities(Game.ITEM).stream().map(item -> item.getItem()).toList());
                    for (int i = 0; i < FEAST.size(); i++) {
                        ItemStack onPlate = table(helper, feastTable(i)).getDish();
                        helper.assertFalse(onPlate.is(ModTags.WARDEN_FEAST), "the Warden should eat everything, but left " + onPlate);
                        left.add(onPlate);
                    }
                    helper.assertTrue(left.stream().anyMatch(stack -> stack.is(Items.ECHO_SHARD)), "expected echo shards among " + left);
                    helper.assertTrue(left.stream().anyMatch(stack -> stack.is(Items.SCULK_CATALYST)), "expected a sculk catalyst among " + left);
                    helper.assertValueEqual(left.stream().filter(stack -> stack.is(Items.BOWL)).mapToInt(ItemStack::getCount).sum(), 5, "bowls left");
                    helper.assertTrue(achieved(host, "silent_feast", "silence"), "a silent feast should earn its advancement");
                    helper.assertTrue(achieved(host, "every_guest", "warden"), "the Warden should count as a kind of guest");

                    serveFeast(helper);
                    helper.assertValueEqual(ring(helper, host), RingResult.WARDEN_FULL, "a second feast in one night");
                })
                .thenWaitUntil(() -> helper.assertEntityNotPresent(Game.WARDEN))
                .thenExecute(() -> leave(host))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = WARDEN, timeoutTicks = 2400)
    public static void wardenSkipsAPlateItCannotReach(GameTestHelper helper) {
        layFeast(helper);
        BlockPos walledIn = new BlockPos(17, 2, 7);
        BlockPos.betweenClosed(13, 1, 3, 20, 5, 11).forEach(pos -> helper.setBlock(pos.immutable(), Blocks.STONE));
        helper.setBlock(walledIn, ModBlocks.SUPPER_TABLE.get());
        helper.setBlock(walledIn.above(), Blocks.AIR);
        table(helper, walledIn).setDish(new ItemStack(Items.BEETROOT_SOUP));
        ringSoon(helper);
        helper.startSequence()
                .thenIdle(10)
                .thenWaitUntil(() -> helper.assertTrue(candelabra(helper).getDinner() == null, "the feast should end"))
                .thenExecute(() -> {
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, true);
                    helper.assertTrue(table(helper, walledIn).getDish().is(Items.BEETROOT_SOUP), "nobody could reach this plate");
                    for (int i = 0; i < FEAST.size(); i++) {
                        helper.assertFalse(table(helper, feastTable(i)).getDish().is(ModTags.WARDEN_FEAST), "the other plates should be empty");
                    }
                })
                .thenWaitUntil(() -> helper.assertEntityNotPresent(Game.WARDEN))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = WARDEN, timeoutTicks = 2400)
    public static void aFeastWithASingleNoiseIsNotSilent(GameTestHelper helper) {
        layFeast(helper);
        ServerPlayer host = guestOfHonour(helper);
        helper.runAfterDelay(5, () -> helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "bell"));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.findOneEntity(Game.WARDEN) instanceof Warden warden && GuestState.of(warden).phase() == GuestState.Phase.SEATED, "the Warden should start eating"))
                .thenExecute(() -> {
                    helper.getLevel().gameEvent(host, GameEvent.BLOCK_PLACE, helper.absolutePos(new BlockPos(10, 2, 14)));
                    helper.assertValueEqual(noises(helper), 1, "noises");
                })
                .thenWaitUntil(() -> helper.assertTrue(candelabra(helper).getDinner() == null, "the feast should end"))
                .thenExecute(() -> {
                    helper.assertTrue(achieved(host, "first_dinner", "dinner"), "the Warden should still have eaten");
                    helper.assertFalse(achieved(host, "silent_feast", "silence"), "but it did hear something");
                    leave(host);
                })
                .thenWaitUntil(() -> helper.assertEntityNotPresent(Game.WARDEN))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = WARDEN, timeoutTicks = 1200)
    public static void wardenForgivesTwoNoisesButNotThree(GameTestHelper helper) {
        layFeast(helper);
        Player host = helper.makeMockPlayer(GameType.SURVIVAL);
        host.snapTo(helper.absoluteVec(new Vec3(10.5, 2, 13.5)));
        BlockPos noise = helper.absolutePos(new BlockPos(10, 2, 14));
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(5, () -> helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "bell"));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.findOneEntity(Game.WARDEN) instanceof Warden warden && GuestState.of(warden).phase() == GuestState.Phase.SEATED, "the Warden should start eating"))
                .thenExecute(() -> {
                    host.setShiftKeyDown(true);
                    level.gameEvent(host, GameEvent.STEP, noise);
                    level.gameEvent(null, GameEvent.BLOCK_PLACE, noise);
                    level.gameEvent(GameEvent.BLOCK_PLACE, noise, GameEvent.Context.of(host, Game.item("white_wool").getBlock().defaultBlockState()));
                    helper.assertValueEqual(noises(helper), 0, "noises after sneaking, a noise nobody made, and wool");
                    level.gameEvent(host, GameEvent.BLOCK_PLACE, noise);
                    level.gameEvent(host, GameEvent.BLOCK_PLACE, noise);
                    helper.assertValueEqual(noises(helper), 1, "noises made at the same moment");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    level.gameEvent(host, GameEvent.CONTAINER_OPEN, noise);
                    helper.assertValueEqual(noises(helper), 2, "noises");
                    Warden warden = helper.findOneEntity(Game.WARDEN);
                    helper.assertTrue(warden.getTarget() == null, "the Warden should still be holding back");
                    helper.assertFalse(warden.canTargetEntity(host), "and not even consider the host");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    level.gameEvent(host, GameEvent.EAT, noise);
                    Warden warden = helper.findOneEntity(Game.WARDEN);
                    helper.assertTrue(candelabra(helper).getDinner() == null, "the feast should be over");
                    helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, false);
                    helper.assertTrue(warden.getTarget() == host, "the Warden should be after the host");
                    helper.assertFalse(GuestState.of(warden).isActive(), "and no longer be a guest");
                    warden.discard();
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = WARDEN, timeoutTicks = 1600)
    public static void wardenFeastSurvivesAReloadWithoutASecondWarden(GameTestHelper helper) {
        layFeast(helper);
        helper.runAfterDelay(5, () -> helper.assertValueEqual(ring(helper), RingResult.STARTED, "bell"));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.findOneEntity(Game.WARDEN) instanceof Warden warden && GuestState.of(warden).phase() == GuestState.Phase.SEATED, "the Warden should start eating"))
                .thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    BlockPos pos = helper.absolutePos(CANDLES);
                    CompoundTag savedCandles = candelabra(helper).saveWithFullMetadata(level.registryAccess());
                    Warden warden = helper.findOneEntity(Game.WARDEN);
                    var savedWarden = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                    helper.assertTrue(warden.save(savedWarden), "the Warden should be saved");
                    warden.discard();
                    level.removeBlockEntity(pos);
                    level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), savedCandles, level.registryAccess()));
                    level.addFreshEntity(Game.loadEntity(level, savedWarden.buildResult()));
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(candelabra(helper).getDinner() instanceof WardenFeast, "the feast should resume");
                    helper.assertValueEqual(helper.getEntities(Game.WARDEN).size(), 1, "Wardens after the reload");
                })
                .thenWaitUntil(() -> helper.assertTrue(candelabra(helper).getDinner() == null, "the feast should end"))
                .thenWaitUntil(() -> helper.assertEntityNotPresent(Game.WARDEN))
                .thenExecute(() -> helper.assertBlockProperty(CANDLES, CandelabraBlock.LIT, true))
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = WARDEN, timeoutTicks = 600)
    public static void wildWardensRespectTheTruce(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = helper.makeMockPlayer(GameType.SURVIVAL);
        host.snapTo(helper.absoluteVec(new Vec3(8.5, 2, 9.5)));
        Warden warden = helper.spawn(Game.WARDEN, new BlockPos(18, 2, 18));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(warden.canTargetEntity(host), "without a dinner the host is fair game");
            helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "bell");
            helper.assertFalse(warden.canTargetEntity(host), "in the candlelight the host is safe");
            host.snapTo(helper.absoluteVec(new Vec3(10.5, 2, 20.5)));
            helper.assertTrue(warden.canTargetEntity(host), "outside the candlelight the host is fair game again");
            warden.discard();
            helper.succeed();
        });
    }

    // ---- Helpers ----

    private static Mob phantom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8, 22, 12);
        Mob phantom = guest(helper, Game.PHANTOM, pos);
        // Gives it a place to circle around. Without one it heads for the middle of the world.
        phantom.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(helper.absolutePos(pos)), EntitySpawnReason.EVENT, null);
        return phantom;
    }

    private static BlockPos feastTable(int index) {
        return new BlockPos(8 + index, 2, 10);
    }

    private static void serveFeast(GameTestHelper helper) {
        for (int i = 0; i < FEAST.size(); i++) {
            table(helper, feastTable(i)).setDish(new ItemStack(FEAST.get(i)));
        }
    }

    private static void layFeast(GameTestHelper helper) {
        layTable(helper, ItemStack.EMPTY);
        for (int i = 0; i < FEAST.size(); i++) {
            helper.setBlock(feastTable(i), ModBlocks.SUPPER_TABLE.get());
        }
        serveFeast(helper);
        Holder<Biome> deepDark = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DEEP_DARK);
        FillBiomeCommand.fill(helper.getLevel(), helper.absolutePos(new BlockPos(5, 0, 2)), helper.absolutePos(new BlockPos(15, 8, 12)), deepDark);
        helper.assertTrue(helper.getLevel().getBiome(helper.absolutePos(CANDLES)).is(Biomes.DEEP_DARK), "the test should take place in the Deep Dark");
    }

    private static int noises(GameTestHelper helper) {
        return ((WardenFeast) candelabra(helper).getDinner()).noises();
    }

    /** A player the server knows about, for the gifts that depend on the host's statistics and advancements. */
    @SuppressWarnings("removal")
    private static ServerPlayer guestOfHonour(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(helper.absoluteVec(new Vec3(8.5, 2, 8.5)));
        return player;
    }

    private static CraftingInput input(ItemStack... stacks) {
        ItemStack[] grid = Arrays.copyOf(stacks, 9);
        Arrays.setAll(grid, i -> grid[i] == null ? ItemStack.EMPTY : grid[i]);
        return CraftingInput.of(3, 3, Arrays.asList(grid));
    }

    private static Optional<RecipeHolder<CraftingRecipe>> recipe(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack... stacks) {
        CraftingInput input = input(stacks);
        return recipe(helper, input).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }
}
