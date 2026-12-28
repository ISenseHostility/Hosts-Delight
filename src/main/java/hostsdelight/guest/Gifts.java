package hostsdelight.guest;

import hostsdelight.HostsDelight;
import hostsdelight.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** What guests leave on their plates. */
public final class Gifts {
    private static final int ARROWS = 8;
    /** Arrows pass their effect on in full, so the long effects of a good meal are cut to something fair. */
    private static final int HARMFUL_ARROW_TICKS = 300;
    private static final int OTHER_ARROW_TICKS = 1200;
    private static final ResourceKey<LootTable> ZOMBIE_WITHOUT_CROPS = ResourceKey.create(Registries.LOOT_TABLE, HostsDelight.id("gifts/zombie"));

    /** The gift for a finished dish. A zombie with crops to tend gives its time instead, so its list is empty. */
    static List<ItemStack> from(Mob guest, GuestType type, ItemStack dish, boolean willTendCrops) {
        return switch (type) {
            case ZOMBIE -> willTendCrops ? List.of() : roll(guest, ZOMBIE_WITHOUT_CROPS);
            case SKELETON -> List.of(arrowsFlavouredWith(dish, guest));
            case CREEPER -> List.of(new ItemStack(ModItems.CONTAINED_BURP.get(), guest instanceof Creeper creeper && creeper.isPowered() ? 3 : 1));
        };
    }

    public static ItemStack arrowsFlavouredWith(ItemStack dish, Mob guest) {
        List<MobEffectInstance> effects = effectsOf(dish, guest);
        if (effects.isEmpty()) {
            return new ItemStack(Items.ARROW, ARROWS);
        }
        ItemStack arrows = new ItemStack(Items.TIPPED_ARROW, ARROWS);
        arrows.set(DataComponents.POTION_CONTENTS, new PotionContents(java.util.Optional.empty(), java.util.Optional.empty(), effects));
        arrows.set(DataComponents.ITEM_NAME, Component.translatable("item.hostsdelight.flavoured_arrow", dish.getHoverName()));
        return arrows;
    }

    private static List<MobEffectInstance> effectsOf(ItemStack dish, Mob guest) {
        List<MobEffectInstance> effects = new ArrayList<>();
        FoodProperties food = dish.getFoodProperties(guest);
        if (food != null) {
            food.effects().forEach(possible -> effects.add(forArrow(possible.effect())));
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

    private static List<ItemStack> roll(Mob guest, ResourceKey<LootTable> table) {
        ServerLevel level = (ServerLevel) guest.level();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, guest)
                .withParameter(LootContextParams.ORIGIN, guest.position())
                .create(LootContextParamSets.GIFT);
        return level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params);
    }

    static ItemStack emptyContainer(ItemStack dish, Mob guest) {
        if (dish.hasCraftingRemainingItem()) {
            return dish.getCraftingRemainingItem();
        }
        FoodProperties food = dish.getFoodProperties(guest);
        return food == null ? ItemStack.EMPTY : food.usingConvertsTo().map(ItemStack::copy).orElse(ItemStack.EMPTY);
    }

    private Gifts() {
    }
}
