package hostsdelight.compat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;

/** Minecraft 26.4 turned the sounds of blocks into a registry, and food can be silent there. */
public final class Sounds {
    public static BlockBehaviour.Properties lantern(BlockBehaviour.Properties properties) {
        return properties.sound(SoundType.LANTERN);
    }

    public static BlockBehaviour.Properties anvil(BlockBehaviour.Properties properties) {
        return properties.sound(SoundType.ANVIL);
    }

    public static BlockBehaviour.Properties crop(BlockBehaviour.Properties properties) {
        return properties.sound(SoundType.CROP);
    }

    public static BlockBehaviour.Properties wood(BlockBehaviour.Properties properties, WoodType type) {
        return properties.sound(type.soundType());
    }

    public static SoundEvent ofEating(ItemStack food) {
        Consumable consumable = food.get(DataComponents.CONSUMABLE);
        return consumable == null ? SoundEvents.GENERIC_EAT.value() : consumable.sound().value();
    }

    private Sounds() {
    }
}
