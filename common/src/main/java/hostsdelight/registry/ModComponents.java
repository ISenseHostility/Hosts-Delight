package hostsdelight.registry;

import com.mojang.serialization.Codec;
import hostsdelight.Platform;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;

public final class ModComponents {
    /** Marks a dish a witch has already seen to, so that no dish is seasoned twice. */
    public static final Supplier<DataComponentType<Unit>> BEWITCHED = Platform.INSTANCE.register(BuiltInRegistries.DATA_COMPONENT_TYPE, "bewitched",
            () -> DataComponentType.<Unit>builder().persistent(Codec.unit(Unit.INSTANCE)).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)).build());

    public static void register() {
    }

    private ModComponents() {
    }
}
