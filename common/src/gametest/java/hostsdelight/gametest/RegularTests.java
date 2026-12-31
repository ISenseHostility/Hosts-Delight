package hostsdelight.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.guest.Dinners;
import hostsdelight.guest.GuestState;
import hostsdelight.guest.GuestType;
import hostsdelight.guest.Guestbook;
import hostsdelight.guest.Guestbooks;
import hostsdelight.guest.KnownGuest;
import hostsdelight.guest.Milestones;
import hostsdelight.guest.RingResult;
import hostsdelight.network.OpenGuestbookPayload;
import hostsdelight.registry.ModBlocks;
import hostsdelight.registry.ModItems;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static hostsdelight.gametest.DinnerTests.ARENA;
import static hostsdelight.gametest.DinnerTests.achieved;
import static hostsdelight.gametest.DinnerTests.chairFacing;
import static hostsdelight.gametest.DinnerTests.floor;
import static hostsdelight.gametest.DinnerTests.leave;
import static hostsdelight.gametest.DinnerTests.night;
import static hostsdelight.gametest.DinnerTests.table;
import static hostsdelight.gametest.DinnerTests.waitForLight;

/** Guests who come back night after night, and the book that remembers them. The table stands in the middle of a wide dark floor. */
public class RegularTests {
    private static final String GROUNDS = "hostsdelight:grounds";
    private static final String REGULARS = "regulars", THREE_NIGHTS = "three_nights", DAWN = "dawn", HOSTS = "hosts";
    private static final BlockPos TABLE = new BlockPos(23, 2, 23);
    private static final BlockPos CHAIR = TABLE.south();
    private static final BlockPos TABLE_2 = TABLE.east();
    private static final BlockPos CHAIR_2 = CHAIR.east();
    private static final BlockPos CANDLES = new BlockPos(23, 2, 20);
    private static final BlockPos BELL = new BlockPos(25, 2, 20);

    // Guests come from up to 22 blocks away, which keeps them on their own floor.
    private static void regularNight(ServerLevel level) {
        night(level);
        HostsConfig.INVITE_RANGE.set(22);
    }

    @BeforeBatch(batch = REGULARS)
    public static void beforeRegulars(ServerLevel level) {
        regularNight(level);
    }

    @BeforeBatch(batch = THREE_NIGHTS)
    public static void beforeThreeNights(ServerLevel level) {
        regularNight(level);
    }

    @BeforeBatch(batch = DAWN)
    public static void beforeDawn(ServerLevel level) {
        regularNight(level);
    }

    /** Tests with a player who is really in the game. Mobs that are far away from one vanish, so they would lose the guests of others. */
    @BeforeBatch(batch = HOSTS)
    public static void beforeHosts(ServerLevel level) {
        regularNight(level);
    }

    // ---- Coming back ----

    @GameTest(template = GROUNDS, batch = THREE_NIGHTS, timeoutTicks = 8000)
    public static void theSameGuestComesBackAndBecomesARegular(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.MOONMILK_CHOWDER.get()));
        ServerLevel level = helper.getLevel();
        Player host = host(helper);
        Mob first = wild(helper, Game.SKELETON, new BlockPos(20, 2, 30));
        UUID id = first.getUUID();
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(arrows(helper), 8, "arrows after the first visit"))
                .thenExecute(() -> {
                    helper.assertValueEqual(book(helper, host).get(id).visits(), 1, "visits");
                    helper.assertFalse(first.hasCustomName(), "one visit does not make a regular");
                    first.discard(); // Burnt up at dawn, say.
                    nextNight(helper, host);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(arrows(helper), 8, "arrows after the second visit"))
                .thenExecute(() -> {
                    helper.assertValueEqual(book(helper, host).get(id).visits(), 2, "visits");
                    level.getEntity(id).discard();
                    nextNight(helper, host);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(arrows(helper), 16, "arrows from a brand new regular"))
                .thenExecute(() -> {
                    KnownGuest known = book(helper, host).get(id);
                    helper.assertTrue(known.isRegular(), "three visits make a regular");
                    helper.assertValueEqual(level.getEntity(id).getCustomName().getString(), known.regular().get().name(), "name");
                    helper.assertValueEqual(book(helper, host).page("skeleton").visits(), 3, "visits on the skeleton page");
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getEntity(id) == null, "a regular should go home after dinner"))
                .thenExecute(() -> nextNight(helper, host))
                .thenWaitUntil(() -> helper.assertTrue(level.getEntity(id) != null, "the regular should come when the bell rings"))
                .thenIdle(25)
                .thenExecute(() -> helper.assertValueEqual(table(helper, TABLE).getNapkin(), book(helper, host).get(id).regular().get().napkin(), "napkin beside the plate"))
                .thenWaitUntil(() -> helper.assertValueEqual(arrows(helper), 16, "arrows from a regular"))
                .thenWaitUntil(() -> helper.assertTrue(table(helper, TABLE).getNapkin() == null, "the napkin should be cleared away"))
                .thenExecute(() -> helper.assertValueEqual(book(helper, host).get(id).visits(), 4, "visits"))
                .thenSucceed();
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 3000)
    public static void guestsComeBackLookingTheSame(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(ModItems.BLAZING_CHILI.get()));
        helper.setBlock(CHAIR_2, chairFacing(Direction.NORTH));
        Player host = host(helper);

        Zombie husk = wild(helper, Game.HUSK, new BlockPos(5, 2, 5));
        husk.setBaby(true);
        Creeper creeper = wild(helper, Game.CREEPER, new BlockPos(5, 2, 8));
        LightningBolt bolt = Game.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.EVENT);
        creeper.thunderHit(helper.getLevel(), bolt);
        creeper.clearFire();
        remember(helper, host, husk, Items.RABBIT_STEW, 1);
        remember(helper, host, creeper, ModItems.BLAZING_CHILI.get(), 1);
        UUID huskId = husk.getUUID();
        UUID creeperId = creeper.getUUID();
        husk.discard();
        creeper.discard();
        ringSoon(helper, host);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getLevel().getEntity(huskId) instanceof Zombie zombie && zombie.getType() == Game.HUSK && zombie.isBaby() && !zombie.isPassenger(), "the baby husk should come back");
            helper.assertTrue(helper.getLevel().getEntity(creeperId) instanceof Creeper charged && charged.isPowered(), "the charged creeper should come back");
        });
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 1500, skyAccess = true)
    public static void phantomsComeBackFromTheSky(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LULLABY_TEA.get()));
        Player host = host(helper);
        Mob phantom = wild(helper, Game.PHANTOM, new BlockPos(5, 5, 5));
        remember(helper, host, phantom, ModItems.LULLABY_TEA.get(), 3);
        phantom.discard();
        ringSoon(helper, host);
        // Regulars bring twice as much, and a phantom has only one thing to give twice of.
        helper.succeedWhen(() -> helper.assertTrue(table(helper, TABLE).getDish().is(Items.PHANTOM_MEMBRANE), "a regular phantom should leave a membrane"));
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 600)
    public static void nobodyStepsOutOfTheLight(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        for (int x = 0; x < 47; x++) {
            for (int z = 0; z < 47; z++) {
                if (x % 6 == 0 && z % 6 == 0) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.SEA_LANTERN);
                }
            }
        }
        Player host = host(helper);
        Mob zombie = wild(helper, Game.ZOMBIE, new BlockPos(5, 2, 5));
        remember(helper, host, zombie, Items.RABBIT_STEW, 3);
        UUID id = zombie.getUUID();
        zombie.discard();
        waitForLight(helper, 46);
        ringSoon(helper, host);
        helper.onEachTick(() -> helper.assertTrue(helper.getLevel().getEntity(id) == null, "guests must not appear where monsters could not spawn"));
        helper.runAfterDelay(500, helper::succeed);
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 1500)
    public static void aGuestWhoIsStillAroundIsNotDoubled(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = host(helper);
        Mob zombie = wild(helper, Game.ZOMBIE, new BlockPos(20, 2, 33));
        remember(helper, host, zombie, Items.RABBIT_STEW, 1);
        ringSoon(helper, host);
        helper.onEachTick(() -> helper.assertTrue(helper.getEntities(Game.ZOMBIE).size() <= 1, "there should only ever be one"));
        helper.succeedWhen(() -> helper.assertValueEqual(book(helper, host).get(zombie.getUUID()).visits(), 2, "visits"));
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 1500)
    public static void aGuestWhoGetsLostWaitsBeforeTryingAgain(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = host(helper);
        Mob zombie = wild(helper, Game.ZOMBIE, new BlockPos(5, 2, 5));
        remember(helper, host, zombie, Items.RABBIT_STEW, 3);
        UUID id = zombie.getUUID();
        zombie.discard();
        ringSoon(helper, host);
        long[] lost = {0};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getEntity(id) != null, "the regular should come"))
                .thenExecute(() -> {
                    helper.getLevel().getEntity(id).discard();
                    lost[0] = helper.getTick();
                })
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getEntity(id) != null, "the regular should try again"))
                .thenExecute(() -> helper.assertTrue(helper.getTick() - lost[0] >= 150, "but not after only " + (helper.getTick() - lost[0]) + " ticks"))
                .thenSucceed();
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 2500)
    public static void aNameTagKeepsARegularAround(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = host(helper);
        Mob pet = wild(helper, Game.ZOMBIE, new BlockPos(20, 2, 30));
        pet.setCustomName(Component.literal("Gerald"));
        pet.setPersistenceRequired();
        remember(helper, host, pet, Items.RABBIT_STEW, 2);
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(pet).phase(), GuestState.Phase.LEAVING, "phase"))
                .thenExecute(() -> {
                    helper.assertValueEqual(book(helper, host).get(pet.getUUID()).regular().orElseThrow().name(), "Gerald", "name of the regular");
                    helper.assertTrue(book(helper, host).get(pet.getUUID()).settled(), "it lives here");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(GuestState.of(pet).phase(), GuestState.Phase.IDLE, "phase"))
                .thenExecute(() -> {
                    helper.assertTrue(pet.isAlive() && !pet.isRemoved(), "someone's pet must not vanish after dinner");
                    // Renamed with another tag: the book follows.
                    pet.setCustomName(Component.literal("Geraldine"));
                    remember(helper, host, pet, Items.RABBIT_STEW, 3);
                    helper.assertValueEqual(book(helper, host).get(pet.getUUID()).regular().orElseThrow().name(), "Geraldine", "new name");
                    pet.hurt(helper.getLevel().damageSources().onFire(), 1000.0F);
                    helper.assertFalse(book(helper, host).get(pet.getUUID()).settled(), "after an accident it has to be called back");
                })
                .thenSucceed();
    }

    // ---- Friends and former friends ----

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 1500)
    public static void regularsStayFriendlyWhenTheTruceBreaks(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(ModItems.LEFTOVER_HASH.get()));
        helper.setBlock(CHAIR_2, chairFacing(Direction.NORTH));
        Player host = host(helper);
        Player other = host(helper);
        Mob regular = wild(helper, Game.ZOMBIE, new BlockPos(20, 2, 30));
        Mob stranger = wild(helper, Game.ZOMBIE, new BlockPos(27, 2, 30));
        remember(helper, host, regular, Items.RABBIT_STEW, 3);
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(isSeated(regular) && isSeated(stranger), "both should sit down"))
                .thenExecute(() -> {
                    stranger.hurt(helper.getLevel().damageSources().playerAttack(host), 1.0F);
                    helper.assertTrue(candelabra(helper).getDinner() == null, "the truce should be over");
                    helper.assertTrue(stranger.getTarget() == host, "the stranger should attack");
                    helper.assertValueEqual(GuestState.of(regular).phase(), GuestState.Phase.LEAVING, "phase of the regular");
                    regular.setTarget(host);
                    helper.assertTrue(regular.getTarget() == null, "a regular never attacks its host");
                    stranger.discard();
                })
                .thenWaitUntil(() -> helper.assertTrue(regular.isRemoved(), "the regular should go home"))
                .thenExecute(() -> {
                    helper.assertTrue(book(helper, host).get(regular.getUUID()).isRegular(), "and still be a regular");
                    helper.assertTrue(Guestbooks.isRegularOf(regular, host.getUUID()) && !Guestbooks.isRegularOf(regular, other.getUUID()), "but only of its own host");
                })
                .thenSucceed();
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 1500)
    public static void hittingARegularLosesItForGood(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = host(helper);
        Mob regular = wild(helper, Game.ZOMBIE, new BlockPos(20, 2, 30));
        remember(helper, host, regular, Items.RABBIT_STEW, 3);
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(isSeated(regular), "the regular should sit down"))
                .thenExecute(() -> {
                    regular.hurt(helper.getLevel().damageSources().playerAttack(host), 1.0F);
                    helper.assertTrue(book(helper, host).get(regular.getUUID()) == null, "it should be crossed out of the book");
                    helper.assertTrue(regular.getTarget() == host, "and be after the host");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, batch = REGULARS)
    public static void onlyPlayersCanKillAGuestForGood(GameTestHelper helper) {
        floor(helper);
        Player host = host(helper);
        Player hunter = host(helper);
        Mob burnt = wild(helper, Game.ZOMBIE, new BlockPos(5, 2, 5));
        Mob hunted = wild(helper, Game.ZOMBIE, new BlockPos(9, 2, 5));
        remember(helper, host, burnt, Items.RABBIT_STEW, 3);
        remember(helper, host, hunted, Items.RABBIT_STEW, 3);
        burnt.hurt(helper.getLevel().damageSources().onFire(), 1000.0F);
        hunted.hurt(helper.getLevel().damageSources().playerAttack(hunter), 1000.0F);
        helper.assertTrue(burnt.isDeadOrDying() && hunted.isDeadOrDying(), "both should be dead");
        helper.assertTrue(book(helper, host).get(burnt.getUUID()) != null, "a guest who burnt up can come again");
        helper.assertTrue(book(helper, host).get(hunted.getUUID()) == null, "a guest killed by any player cannot");
        helper.succeed();
    }

    @GameTest(template = GROUNDS, batch = DAWN, timeoutTicks = 1500, skyAccess = true)
    public static void regularsAreGoneBeforeTheSunHurtsThem(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        Player host = host(helper);
        Mob regular = wild(helper, Game.ZOMBIE, new BlockPos(20, 2, 30));
        remember(helper, host, regular, Items.RABBIT_STEW, 3);
        ringSoon(helper, host);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(isSeated(regular), "the regular should sit down"))
                .thenExecute(() -> Game.setTime(helper.getLevel(), 24000))
                .thenWaitUntil(() -> helper.assertTrue(regular.isRemoved(), "the regular should go home at dawn"))
                .thenExecute(() -> helper.assertTrue(regular.isAlive() || regular.getHealth() > 0.0F, "and get there in one piece"))
                .thenSucceed();
    }

    // ---- Advancements ----

    @GameTest(template = GROUNDS, batch = HOSTS, timeoutTicks = 1500)
    public static void theFirstDinnerEarnsAnAdvancement(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.LEFTOVER_HASH.get()));
        ServerPlayer host = helper.makeMockServerPlayerInLevel();
        host.snapTo(helper.absoluteVec(new Vec3(21.5, 2, 21.5)));
        wild(helper, Game.HUSK, new BlockPos(20, 2, 30));
        ringSoon(helper, host);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> helper.assertFalse(achieved(host, "first_dinner", "dinner"), "ringing the bell should not be enough"))
                .thenWaitUntil(() -> helper.assertTrue(achieved(host, "first_dinner", "dinner"), "a guest who ate should earn the host an advancement"))
                .thenExecute(() -> {
                    helper.assertTrue(achieved(host, "every_guest", "zombie"), "a husk should count as a zombie");
                    helper.assertFalse(achieved(host, "every_guest", "skeleton"), "but not as a skeleton");
                    helper.assertFalse(achieved(host, "first_regular", "regular"), "and nobody is a regular after one visit");
                    leave(host);
                })
                .thenSucceed();
    }

    /** Guestbooks from before there were advancements hold all that is needed. */
    @GameTest(template = ARENA, batch = HOSTS)
    public static void openingAnOldGuestbookEarnsWhatIsInIt(GameTestHelper helper) {
        floor(helper);
        ServerPlayer host = helper.makeMockServerPlayerInLevel();
        remember(helper, host, wild(helper, Game.WITCH, new BlockPos(5, 2, 5)), ModItems.SWAMP_GUMBO.get(), 3);
        remember(helper, host, wild(helper, Game.SPIDER, new BlockPos(9, 2, 5)), ModItems.STICKY_BUN.get(), 1);
        helper.assertFalse(achieved(host, "first_regular", "regular"), "nobody has looked at the book yet");
        Milestones.check(host); // What the Guestbook does when it opens. This player has no screen to open it on.
        helper.assertTrue(achieved(host, "first_dinner", "dinner"), "there were dinners");
        helper.assertTrue(achieved(host, "first_regular", "regular"), "the witch is a regular");
        helper.assertTrue(achieved(host, "every_guest", "witch") && achieved(host, "every_guest", "spider"), "both kinds of guests should count");
        helper.assertFalse(achieved(host, "every_guest", "warden") || achieved(host, "silent_feast", "silence"), "the Warden was never there");
        leave(host);
        helper.succeed();
    }

    /** A kind of guest that is missing from the file could never be ticked off, and one too many would make it impossible. */
    @GameTest(template = ARENA, batch = REGULARS)
    public static void theAdvancementAsksForEveryKindOfGuest(GameTestHelper helper) {
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (String name : List.of("root", "first_dinner", "first_regular", "every_guest", "silent_feast")) {
            helper.assertTrue(advancements.get(HostsDelight.id("host/" + name)) != null, "there should be an advancement " + name);
        }
        Set<String> kinds = new HashSet<>(Arrays.stream(GuestType.values()).map(GuestType::id).toList());
        kinds.add(Guestbook.WARDEN);
        helper.assertValueEqual(advancements.get(HostsDelight.id("host/every_guest")).value().criteria().keySet(), kinds, "kinds of guests");
        helper.succeed();
    }

    // ---- The book ----

    @GameTest(template = ARENA, batch = REGULARS)
    public static void visitsCountOncePerNight(GameTestHelper helper) {
        floor(helper);
        Mob spider = wild(helper, Game.SPIDER, new BlockPos(5, 2, 5));
        Guestbook book = new Guestbook();
        Identifier bun = BuiltInRegistries.ITEM.getKey(ModItems.STICKY_BUN.get()), honey = BuiltInRegistries.ITEM.getKey(Items.HONEY_BOTTLE);
        for (int meal = 0; meal < 5; meal++) {
            book.addMeal(spider, meal == 0 ? honey : bun, 7, 3);
        }
        helper.assertValueEqual(book.get(spider.getUUID()).visits(), 1, "visits after five meals in a night");
        helper.assertValueEqual(book.page("spider").visits(), 1, "visits on the spider page");
        helper.assertValueEqual(book.page("spider").enjoyed(), List.of(honey, bun), "dishes on the spider page");
        helper.assertValueEqual(book.get(spider.getUUID()).favouriteDish().orElseThrow(), bun, "favourite dish");
        book.addMeal(spider, bun, 8, 3);
        helper.assertFalse(book.get(spider.getUUID()).isRegular(), "two nights are not enough");
        helper.assertTrue(book.addMeal(spider, bun, 9, 3).isRegular(), "three nights are");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = REGULARS)
    public static void theBookForgetsStrangersButNeverRegulars(GameTestHelper helper) {
        Guestbook book = new Guestbook();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            Mob regular = Game.CREEPER.create(helper.getLevel(), EntitySpawnReason.EVENT);
            for (int visit = 0; visit < 3; visit++) {
                book.addMeal(regular, BuiltInRegistries.ITEM.getKey(ModItems.BLAZING_CHILI.get()), visit, 3);
            }
            names.add(book.get(regular.getUUID()).regular().orElseThrow().name());
        }
        helper.assertValueEqual(names.size(), 20, "different names");
        helper.assertValueEqual((int) book.guests().stream().map(guest -> guest.regular().get().napkin()).distinct().count(), 16, "napkin colours in use");
        Mob oldest = Game.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.EVENT);
        book.addMeal(oldest, BuiltInRegistries.ITEM.getKey(ModItems.LEFTOVER_HASH.get()), 10, 3);
        for (int i = 0; i < 24; i++) {
            book.addMeal(Game.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.EVENT), BuiltInRegistries.ITEM.getKey(ModItems.LEFTOVER_HASH.get()), 11 + i, 3);
        }
        helper.assertValueEqual(book.guests().size(), 44, "guests remembered");
        helper.assertTrue(book.get(oldest.getUUID()) == null, "the stranger not seen for longest should be forgotten");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = REGULARS)
    public static void theBookSurvivesSavingAndSending(GameTestHelper helper) {
        floor(helper);
        Player host = host(helper);
        Mob witch = wild(helper, Game.WITCH, new BlockPos(5, 2, 5));
        remember(helper, host, witch, ModItems.SWAMP_GUMBO.get(), 3);
        // A dish from a mod that has been removed since.
        Guestbooks.of(helper.getLevel().getServer()).write(host.getUUID(), book -> book.addMeal(witch, Identifier.parse("gone:stew"), -50, 3));
        Guestbook book = book(helper, host);

        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved = (CompoundTag) Guestbook.CODEC.encodeStart(ops, book).getOrThrow();
        same(helper, book, Guestbook.CODEC.parse(ops, saved).getOrThrow(), "saving");

        Guestbooks all = Guestbooks.of(helper.getLevel().getServer());
        Guestbooks loaded = Guestbooks.CODEC.parse(ops, Guestbooks.CODEC.encodeStart(ops, all).getOrThrow()).getOrThrow();
        same(helper, book, loaded.read(host.getUUID()), "saving the world");

        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        OpenGuestbookPayload.STREAM_CODEC.encode(buffer, new OpenGuestbookPayload(book, 3));
        OpenGuestbookPayload received = OpenGuestbookPayload.STREAM_CODEC.decode(buffer);
        same(helper, book, received.book(), "sending");
        helper.assertValueEqual(received.visitsToBecomeRegular(), 3, "visits needed");
        helper.succeed();
    }

    /** Before Minecraft 26, the books were in a file with another name. Somebody may have started a new one before the old ones came along. */
    @GameTest(template = ARENA, batch = REGULARS)
    public static void booksFromEarlierVersionsComeAlong(GameTestHelper helper) throws CommandSyntaxException, IOException {
        UUID host = UUID.randomUUID();
        CompoundTag file = TagParser.parseCompoundFully("""
                {DataVersion: 3955, data: {books: {'%s': {
                    pages: {phantom: {visits: 5, enjoyed: ['hostsdelight:lullaby_tea'], insults: ['minecraft:cod']}, warden: {visits: 1, enjoyed: [], insults: []}},
                    guests: [{id: [I; 1, 2, 3, 4], type: 'minecraft:phantom', home: 'minecraft:overworld', looks: {Size: 3}, visits: 5, last_night: 9L, settled: 0b,
                        dishes: {'hostsdelight:lullaby_tea': 5}, regular: {name: 'Zephyr', napkin: 'light_blue'}}]}}}}""".formatted(host));
        Path old = Files.createTempFile("guestbooks", ".dat");
        NbtIo.writeCompressed(file, old);

        Guestbooks books = new Guestbooks();
        Mob witch = wild(helper, Game.WITCH, new BlockPos(5, 2, 5));
        books.write(host, book -> book.addMeal(witch, BuiltInRegistries.ITEM.getKey(ModItems.SWAMP_GUMBO.get()), 12, 3));
        for (int time = 0; time < 2; time++) { // The second time, there is nothing left to add.
            books.addOldBooks(old);
            Guestbook book = books.read(host);
            KnownGuest phantom = book.get(new UUID(0x1_00000002L, 0x3_00000004L));
            helper.assertTrue(phantom != null && phantom.isRegular(), "the regular should be in the book");
            helper.assertValueEqual(phantom.regular().get(), new KnownGuest.Identity("Zephyr", DyeColor.LIGHT_BLUE), "name and napkin");
            helper.assertValueEqual(phantom.visits(), 5, "visits");
            helper.assertValueEqual(phantom.looks().getIntOr("size", 0), 3, "size");
            helper.assertValueEqual(book.page("phantom").visits(), 5, "visits on the phantom page");
            helper.assertValueEqual(book.page("phantom").insults(), List.of(Identifier.parse("minecraft:cod")), "insults on the phantom page");
            helper.assertValueEqual(book.page("warden").visits(), 1, "visits of the Warden");
            helper.assertTrue(book.get(witch.getUUID()) != null, "whoever came since then should stay in the book");
            books = Guestbooks.CODEC.parse(NbtOps.INSTANCE, Guestbooks.CODEC.encodeStart(NbtOps.INSTANCE, books).getOrThrow()).getOrThrow();
        }
        Files.delete(old);
        helper.succeed();
    }

    /** A guest who also came by after the update is still one and the same. */
    @GameTest(template = ARENA, batch = REGULARS)
    public static void aGuestInBothBooksIsWrittenDownOnce(GameTestHelper helper) throws CommandSyntaxException, IOException {
        UUID host = UUID.randomUUID();
        Mob spider = wild(helper, Game.SPIDER, new BlockPos(5, 2, 5));
        Identifier bun = BuiltInRegistries.ITEM.getKey(ModItems.STICKY_BUN.get());
        Guestbook before = new Guestbook();
        for (int night = 1; night <= 3; night++) {
            before.addMeal(spider, bun, night, 3);
        }
        CompoundTag data = new CompoundTag();
        CompoundTag oldBooks = new CompoundTag();
        oldBooks.put(host.toString(), Guestbook.CODEC.encodeStart(NbtOps.INSTANCE, before).getOrThrow());
        data.put("books", oldBooks);
        CompoundTag file = new CompoundTag();
        file.put("data", data);
        Path old = Files.createTempFile("guestbooks", ".dat");
        NbtIo.writeCompressed(file, old);

        Guestbooks books = new Guestbooks();
        books.write(host, book -> book.addMeal(spider, bun, 4, 3));
        books.addOldBooks(old);
        Files.delete(old);
        KnownGuest known = books.read(host).get(spider.getUUID());
        helper.assertValueEqual(books.read(host).guests().size(), 1, "guests");
        helper.assertValueEqual(known.visits(), 4, "visits");
        helper.assertValueEqual(known.lastNight(), 4L, "last night");
        helper.assertValueEqual(known.dishes().get(bun), 4, "buns");
        helper.assertValueEqual(known.regular(), before.get(spider.getUUID()).regular(), "name and napkin");
        helper.succeed();
    }

    @GameTest(template = GROUNDS, batch = REGULARS, timeoutTicks = 1200)
    public static void insultsAreNotedDown(GameTestHelper helper) {
        layTable(helper, new ItemStack(ModItems.CHORUS_COMPOTE.get()));
        helper.setBlock(TABLE_2, ModBlocks.SUPPER_TABLE.get());
        table(helper, TABLE_2).setDish(new ItemStack(Items.PUMPKIN_PIE));
        Player host = host(helper);
        Mob enderman = wild(helper, Game.ENDERMAN, new BlockPos(20, 2, 30));
        ringSoon(helper, host);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(book(helper, host).page("enderman").insults(), List.of(BuiltInRegistries.ITEM.getKey(Items.PUMPKIN_PIE)), "insults");
            helper.assertTrue(book(helper, host).get(enderman.getUUID()) == null, "someone who did not eat is no guest");
        });
    }

    // ---- Helpers ----

    private static void same(GameTestHelper helper, Guestbook expected, Guestbook actual, String after) {
        helper.assertValueEqual(List.copyOf(actual.guests()), List.copyOf(expected.guests()), "guests after " + after);
        helper.assertValueEqual(actual.page("witch"), expected.page("witch"), "witch page after " + after);
        helper.assertValueEqual(actual.page("witch").enjoyed().size(), 2, "dishes after " + after);
    }

    private static void layTable(GameTestHelper helper, ItemStack dish) {
        floor(helper, 47, 47);
        helper.setBlock(TABLE, ModBlocks.SUPPER_TABLE.get());
        helper.setBlock(CHAIR, chairFacing(Direction.NORTH));
        helper.setBlock(CANDLES, ModBlocks.CANDELABRA.get().defaultBlockState().setValue(CandelabraBlock.LIT, true));
        helper.setBlock(BELL, ModBlocks.DINNER_BELL.get());
        table(helper, TABLE).setDish(dish);
    }

    /** Unlike {@link GameTestHelper#spawn}, this makes a mob that could despawn, as most do. */
    private static <T extends Mob> T wild(GameTestHelper helper, EntityType<T> type, BlockPos pos) {
        T mob = type.create(helper.getLevel(), EntitySpawnReason.EVENT);
        mob.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(pos)));
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static Player host(GameTestHelper helper) {
        Player host = helper.makeMockPlayer(GameType.SURVIVAL);
        host.snapTo(helper.absoluteVec(new Vec3(21.5, 2, 21.5)));
        return host;
    }

    /** Writes a guest down as someone who came on earlier nights. */
    private static void remember(GameTestHelper helper, Player host, Mob mob, Item dish, int visits) {
        Guestbooks.of(helper.getLevel().getServer()).write(host.getUUID(), book -> {
            int before = book.get(mob.getUUID()) == null ? 0 : book.get(mob.getUUID()).visits();
            for (int night = -visits; night < 0; night++) {
                book.addMeal(mob, BuiltInRegistries.ITEM.getKey(dish), night - 1, HostsConfig.VISITS_TO_BECOME_REGULAR.get());
            }
            helper.assertValueEqual(book.get(mob.getUUID()).visits(), before + visits, "visits of " + GuestType.of(mob));
        });
    }

    private static Guestbook book(GameTestHelper helper, Player host) {
        return Guestbooks.of(helper.getLevel().getServer()).read(host.getUUID());
    }

    private static boolean isSeated(Mob mob) {
        return GuestState.of(mob).phase() == GuestState.Phase.SEATED;
    }

    private static int arrows(GameTestHelper helper) {
        ItemStack gift = table(helper, TABLE).getDish();
        return gift.is(Items.TIPPED_ARROW) ? gift.getCount() : 0;
    }

    private static CandelabraBlockEntity candelabra(GameTestHelper helper) {
        return helper.getBlockEntity(CANDLES, CandelabraBlockEntity.class);
    }

    private static RingResult ring(GameTestHelper helper, Player host) {
        return Dinners.ring(helper.getLevel(), helper.absolutePos(BELL), host);
    }

    private static void ringSoon(GameTestHelper helper, Player host) {
        helper.runAfterDelay(5, () -> helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "bell"));
    }

    private static void nextNight(GameTestHelper helper, Player host) {
        if (candelabra(helper).getDinner() != null) {
            candelabra(helper).endDinner(hostsdelight.guest.EndReason.DAWN, null);
        }
        candelabra(helper).setBurnt(0);
        Game.setTime(helper.getLevel(), helper.getLevel().getOverworldClockTime() + 24000L);
        table(helper, TABLE).setDish(new ItemStack(ModItems.MOONMILK_CHOWDER.get()));
        helper.assertValueEqual(ring(helper, host), RingResult.STARTED, "bell on the next night");
    }
}
