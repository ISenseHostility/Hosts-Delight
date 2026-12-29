package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.entity.SeatEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    /** The invisible thing a guest or player rides while sitting on a dining chair. */
    public static final Supplier<EntityType<SeatEntity>> SEAT = Platform.INSTANCE.register(BuiltInRegistries.ENTITY_TYPE, "seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.1F).passengerAttachments(0.0F).noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(20).build(ResourceKey.create(Registries.ENTITY_TYPE, HostsDelight.id("seat"))));

    public static void register() {
    }

    private ModEntities() {
    }
}
