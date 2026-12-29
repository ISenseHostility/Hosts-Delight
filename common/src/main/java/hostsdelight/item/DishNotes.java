package hostsdelight.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** What guests have done to a dish, kept on the dish itself. {@code ItemStackMixin} and {@code LivingEntityMixin} act on it. */
public final class DishNotes {
    public static final int WRAPPED_STACK_SIZE = 64;

    private static final String SILK_WRAPPED = "hostsdelight:silk_wrapped";
    private static final String BEWITCHED = "hostsdelight:bewitched";

    // ---- Silk ----

    public static boolean isWrapped(ItemStack dish) {
        return dish.hasTag() && dish.getTag().contains(SILK_WRAPPED);
    }

    public static void wrap(ItemStack dish) {
        dish.getOrCreateTag().putBoolean(SILK_WRAPPED, true);
    }

    // ---- Witchcraft ----

    /** What a witch stirred into this dish. No dish is seasoned twice. */
    @Nullable
    public static MobEffectInstance seasoning(ItemStack dish) {
        CompoundTag effect = dish.getTagElement(BEWITCHED);
        return effect == null ? null : MobEffectInstance.load(effect);
    }

    public static void season(ItemStack dish, MobEffectInstance effect) {
        dish.addTagElement(BEWITCHED, effect.save(new CompoundTag()));
    }

    // ---- Text ----

    /** Names an item without making it look as if a player did so. */
    public static void name(ItemStack stack, MutableComponent name) {
        stack.setHoverName(name.withStyle(style -> style.withItalic(false)));
    }

    public static void addLore(ItemStack stack, Component line) {
        CompoundTag display = stack.getOrCreateTagElement(ItemStack.TAG_DISPLAY);
        ListTag lore = display.getList(ItemStack.TAG_LORE, Tag.TAG_STRING);
        lore.add(StringTag.valueOf(Component.Serializer.toJson(line)));
        display.put(ItemStack.TAG_LORE, lore);
    }

    private DishNotes() {
    }
}
