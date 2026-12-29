package hostsdelight.compat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;

/** Minecraft 26.4 turned the sounds of blocks into a registry, and food can be silent there. */
public final class Sounds {
    public static BlockBehaviour.Properties lantern(BlockBehaviour.Properties properties) {
        return properties.sound(BlockSoundSets.LANTERN);
    }

    public static BlockBehaviour.Properties anvil(BlockBehaviour.Properties properties) {
        return properties.sound(BlockSoundSets.ANVIL);
    }

    public static BlockBehaviour.Properties crop(BlockBehaviour.Properties properties) {
        return properties.sound(BlockSoundSets.CROP);
    }

    public static BlockBehaviour.Properties wood(BlockBehaviour.Properties properties, WoodType type) {
        return properties.sound(type.blockSoundSet());
    }

    public static SoundEvent ofEating(ItemStack food) {
        Consumable consumable = food.get(DataComponents.CONSUMABLE);
        return consumable == null ? SoundEvents.GENERIC_EAT.value() : consumable.sound().orElse(SoundEvents.GENERIC_EAT).value();
    }

    private Sounds() {
    }
}
