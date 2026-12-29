package hostsdelight.registry;

import hostsdelight.Platform;
import hostsdelight.entity.SeatEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    /**
     * The invisible thing a guest or player rides while sitting on a dining chair.
     * Its real name is no use to {@code build}, which only looks for ways to update old versions of the game's own entities,
     * and complains if there are none.
     */
    public static final Supplier<EntityType<SeatEntity>> SEAT = Platform.INSTANCE.register(BuiltInRegistries.ENTITY_TYPE, "seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.1F).passengerAttachments(0.0F).noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(20).build("minecraft:marker"));

    public static void register() {
    }

    private ModEntities() {
    }
}
