package hostsdelight.registry;

import com.mojang.serialization.Codec;
import hostsdelight.HostsDelight;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HostsDelight.MOD_ID);

    /** Marks a dish a witch has already seen to, so that no dish is seasoned twice. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> BEWITCHED = COMPONENTS.registerComponentType("bewitched",
            builder -> builder.persistent(Codec.unit(Unit.INSTANCE)).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    private ModComponents() {
    }
}
