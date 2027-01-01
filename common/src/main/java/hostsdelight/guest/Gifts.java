package hostsdelight.guest;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.item.DishNotes;
import hostsdelight.mixin.SuspiciousStewAccessor;
import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BowlFoodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SuspiciousStewItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** What guests leave on their plates. */
public final class Gifts {
    private static final int ARROWS = 8;
    private static final int SEASONING_TICKS = 1800;
    /** Arrows pass their effect on in full, so the long effects of a good meal are cut to something fair. */
    private static final int HARMFUL_ARROW_TICKS = 300;
    private static final int OTHER_ARROW_TICKS = 1200;
    private static final ResourceLocation ZOMBIE_WITHOUT_CROPS = HostsDelight.id("gifts/zombie");

    /** The gift for a finished dish. A zombie with crops to tend gives its time instead, so its list is empty. Regulars bring twice as much. */
    static List<ItemStack> from(Dinner dinner, Mob guest, GuestType type, ItemStack dish, boolean willTendCrops) {
        boolean regular = Guestbooks.isRegularOf(guest, dinner.host());
        List<ItemStack> gifts = new ArrayList<>(choose(dinner, guest, type, dish, willTendCrops, regular));
        if (regular) {
            gifts.forEach(gift -> gift.setCount(Math.min(gift.getCount() * 2, gift.getMaxStackSize())));
        }
        return gifts;
    }

    private static List<ItemStack> choose(Dinner dinner, Mob guest, GuestType type, ItemStack dish, boolean willTendCrops, boolean regular) {
        return switch (type) {
            case ZOMBIE -> willTendCrops ? List.of() : roll(guest, ZOMBIE_WITHOUT_CROPS);
            case SKELETON -> List.of(arrowsFlavouredWith(dish));
            case CREEPER -> List.of(new ItemStack(ModItems.CONTAINED_BURP.get(), guest instanceof Creeper creeper && creeper.isPowered() ? 3 : 1));
            case SPIDER -> List.of(new ItemStack(ModItems.SILK_WRAP.get(), 2 + guest.getRandom().nextInt(3)));
            case ENDERMAN -> Souvenirs.fetch(dinner);
            case WITCH -> bewitch(dinner, regular);
            case PHANTOM -> {
                drinkUpInsomnia(dinner);
                yield regular ? List.of(new ItemStack(Items.PHANTOM_MEMBRANE)) : List.of();
            }
        };
    }

    public static ItemStack arrowsFlavouredWith(ItemStack dish) {
        List<MobEffectInstance> effects = effectsOf(dish);
        if (effects.isEmpty()) {
            return new ItemStack(Items.ARROW, ARROWS);
        }
        ItemStack arrows = potion(new ItemStack(Items.TIPPED_ARROW, ARROWS), effects);
        DishNotes.name(arrows, Component.translatable("item.hostsdelight.flavoured_arrow", dish.getHoverName()));
        return arrows;
    }

    /** Without a colour of their own, potions like these would all be pink. */
    private static ItemStack potion(ItemStack stack, List<MobEffectInstance> effects) {
        stack.getOrCreateTag().putInt(PotionUtils.TAG_CUSTOM_POTION_COLOR, PotionUtils.getColor(effects));
        return PotionUtils.setCustomEffects(stack, effects);
    }

    private static List<MobEffectInstance> effectsOf(ItemStack dish) {
        List<MobEffectInstance> effects = new ArrayList<>();
        FoodProperties food = dish.getItem().getFoodProperties();
        if (food != null) {
            food.getEffects().forEach(possible -> effects.add(forArrow(possible.getFirst())));
        }
        MobEffectInstance seasoning = DishNotes.seasoning(dish);
        if (seasoning != null) {
            effects.add(forArrow(seasoning));
        }
        if (dish.is(Items.SUSPICIOUS_STEW)) {
            SuspiciousStewAccessor.hostsdelight$listEffects(dish, effect -> effects.add(forArrow(effect)));
        }
        return effects;
    }

    private static MobEffectInstance forArrow(MobEffectInstance effect) {
        int limit = effect.getEffect().getCategory() == MobEffectCategory.HARMFUL ? HARMFUL_ARROW_TICKS : OTHER_ARROW_TICKS;
        int duration = effect.isInfiniteDuration() ? limit : Math.min(effect.getDuration(), limit);
        return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier());
    }

    /** Stirs a potion effect into another dish on the table, or into a bottle if there is no other dish. */
    private static List<ItemStack> bewitch(Dinner dinner, boolean regular) {
        RandomSource random = dinner.level().random;
        MobEffect seasoning = BuiltInRegistries.MOB_EFFECT.getTag(ModTags.WITCH_SEASONINGS).flatMap(tag -> tag.getRandomElement(random)).map(Holder::value).orElse(MobEffects.LUCK);
        MobEffectInstance effect = new MobEffectInstance(seasoning, seasoning.isInstantenous() ? 1 : regular ? SEASONING_TICKS * 2 : SEASONING_TICKS);

        List<SupperTableBlockEntity> plates = new ArrayList<>(dinner.tables().stream()
                .filter(table -> table.getDish().isEdible() && DishNotes.seasoning(table.getDish()) == null).toList());
        if (plates.stream().anyMatch(table -> !dinner.isSpokenFor(table))) {
            plates.removeIf(dinner::isSpokenFor); // Rather the host's supper than another guest's.
        }
        if (plates.isEmpty()) {
            ItemStack bottle = potion(new ItemStack(Items.POTION), List.of(effect));
            DishNotes.name(bottle, Component.translatable("item.hostsdelight.witchs_thanks"));
            return List.of(bottle);
        }
        SupperTableBlockEntity table = plates.get(random.nextInt(plates.size()));
        Component name = table.getDish().getHoverName();
        ItemStack seasoned = seasoned(table.getDish(), effect);
        if (table.hasGift()) {
            table.leaveGift(seasoned);
        } else {
            table.setDish(seasoned);
        }
        Vec3 plate = Vec3.atBottomCenterOf(table.getBlockPos().above());
        dinner.level().sendParticles(ParticleTypes.WITCH, plate.x, plate.y + 0.3, plate.z, 12, 0.2, 0.2, 0.2, 0.0);
        dinner.tell(Component.translatable("hostsdelight.gift.witch", name));
        return List.of();
    }

    public static ItemStack seasoned(ItemStack dish, MobEffectInstance effect) {
        ItemStack result = dish.copy();
        DishNotes.season(result, effect);
        DishNotes.name(result, Component.translatable("item.hostsdelight.bewitched_dish", dish.getHoverName()));
        // Farmer's Delight lists the effects of each kind of dish, but not that of a single one, so this also says how long it lasts.
        Component name = effect.getEffect().getDisplayName();
        Component described = effect.getEffect().isInstantenous() ? name : Component.translatable("potion.withDuration", name, MobEffectUtil.formatDuration(effect, 1.0F));
        DishNotes.addLore(result, Component.translatable("item.hostsdelight.bewitched_dish.tooltip", described)
                .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE)));
        return result;
    }

    /** Phantoms come for the sleepless, so a well-fed one takes the sleeplessness with it. */
    private static void drinkUpInsomnia(Dinner dinner) {
        for (ServerPlayer player : dinner.level().players()) {
            if (dinner.covers(player) || player.getUUID().equals(dinner.host())) {
                player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            }
        }
        dinner.tell(Component.translatable("hostsdelight.gift.phantom"));
    }

    static List<ItemStack> roll(Mob guest, ResourceLocation table) {
        ServerLevel level = (ServerLevel) guest.level();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, guest)
                .withParameter(LootContextParams.ORIGIN, guest.position())
                .create(LootContextParamSets.GIFT);
        return level.getServer().getLootData().getLootTable(table).getRandomItems(params);
    }

    static ItemStack emptyContainer(ItemStack dish) {
        ItemStack container = Platform.INSTANCE.craftingRemainder(dish);
        if (!container.isEmpty()) {
            return container;
        }
        // The game's own stews keep it to themselves that they come in a bowl.
        return dish.getItem() instanceof BowlFoodItem || dish.getItem() instanceof SuspiciousStewItem ? new ItemStack(Items.BOWL) : ItemStack.EMPTY;
    }

    private Gifts() {
    }
}
