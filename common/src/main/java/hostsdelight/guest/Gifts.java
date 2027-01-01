package hostsdelight.guest;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.compat.Renamed;
import hostsdelight.registry.ModComponents;
import hostsdelight.registry.ModItems;
import hostsdelight.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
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
    private static final ResourceKey<LootTable> ZOMBIE_WITHOUT_CROPS = ResourceKey.create(Registries.LOOT_TABLE, HostsDelight.id("gifts/zombie"));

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
        ItemStack arrows = new ItemStack(Items.TIPPED_ARROW, ARROWS);
        arrows.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), effects, Optional.empty()));
        arrows.set(DataComponents.ITEM_NAME, Component.translatable("item.hostsdelight.flavoured_arrow", dish.getHoverName()));
        return arrows;
    }

    private static List<MobEffectInstance> effectsOf(ItemStack dish) {
        List<MobEffectInstance> effects = new ArrayList<>();
        Consumable consumable = dish.get(DataComponents.CONSUMABLE);
        if (consumable != null) {
            for (ConsumeEffect consumeEffect : consumable.onConsumeEffects()) {
                if (consumeEffect instanceof ApplyStatusEffectsConsumeEffect applied) {
                    applied.effects().forEach(effect -> effects.add(forArrow(effect)));
                }
            }
        }
        SuspiciousStewEffects stew = dish.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        if (stew != null) {
            stew.effects().forEach(entry -> effects.add(forArrow(entry.createEffectInstance())));
        }
        return effects;
    }

    private static MobEffectInstance forArrow(MobEffectInstance effect) {
        int limit = effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL ? HARMFUL_ARROW_TICKS : OTHER_ARROW_TICKS;
        int duration = effect.isInfiniteDuration() ? limit : Math.min(effect.getDuration(), limit);
        return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier());
    }

    /** Stirs a potion effect into another dish on the table, or into a bottle if there is no other dish. */
    private static List<ItemStack> bewitch(Dinner dinner, boolean regular) {
        RandomSource random = dinner.level().getRandom();
        Holder<MobEffect> seasoning = BuiltInRegistries.MOB_EFFECT.getRandomElementOf(ModTags.WITCH_SEASONINGS, random).orElse(MobEffects.LUCK);
        MobEffectInstance effect = new MobEffectInstance(seasoning, Renamed.isInstant(seasoning.value()) ? 1 : regular ? SEASONING_TICKS * 2 : SEASONING_TICKS);

        List<SupperTableBlockEntity> plates = new ArrayList<>(dinner.tables().stream()
                .filter(table -> table.getDish().has(DataComponents.FOOD) && !table.getDish().has(ModComponents.BEWITCHED.get())).toList());
        if (plates.stream().anyMatch(table -> !dinner.isSpokenFor(table))) {
            plates.removeIf(dinner::isSpokenFor); // Rather the host's supper than another guest's.
        }
        if (plates.isEmpty()) {
            ItemStack bottle = new ItemStack(Items.POTION);
            bottle.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), List.of(effect), Optional.empty()));
            bottle.set(DataComponents.ITEM_NAME, Component.translatable("item.hostsdelight.witchs_thanks"));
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
        Consumable eating = result.getOrDefault(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD);
        List<ConsumeEffect> effects = new ArrayList<>(eating.onConsumeEffects());
        effects.add(new ApplyStatusEffectsConsumeEffect(effect));
        result.set(DataComponents.CONSUMABLE, new Consumable(eating.consumeSeconds(), eating.animation(), eating.sound(), eating.hasConsumeParticles(), effects));
        result.set(ModComponents.BEWITCHED.get(), Unit.INSTANCE);
        result.set(DataComponents.ITEM_NAME, Component.translatable("item.hostsdelight.bewitched_dish", dish.getHoverName()));
        List<Component> lore = new ArrayList<>(result.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
        lore.add(Component.translatable("item.hostsdelight.bewitched_dish.tooltip", effect.getEffect().value().getDisplayName())
                .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE)));
        result.set(DataComponents.LORE, new ItemLore(lore));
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

    static List<ItemStack> roll(Mob guest, ResourceKey<LootTable> table) {
        ServerLevel level = (ServerLevel) guest.level();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, guest)
                .withParameter(LootContextParams.ORIGIN, guest.position())
                .create(LootContextParamSets.GIFT);
        return level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params);
    }

    static ItemStack emptyContainer(ItemStack dish) {
        ItemStack container = Platform.INSTANCE.craftingRemainder(dish);
        if (!container.isEmpty()) {
            return container;
        }
        UseRemainder remainder = dish.get(DataComponents.USE_REMAINDER);
        return remainder == null ? ItemStack.EMPTY : remainder.convertInto().create();
    }

    private Gifts() {
    }
}
