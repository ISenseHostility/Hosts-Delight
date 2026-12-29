package hostsdelight.mixin;

import java.util.Set;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Parrot.class)
public interface ParrotAccessor {
    /** The seeds that parrots can be tamed with. */
    @Accessor("TAME_FOOD")
    static Set<Item> hostsdelight$tameFood() {
        throw new AssertionError();
    }
}
