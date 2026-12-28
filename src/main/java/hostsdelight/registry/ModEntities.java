package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.entity.SeatEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HostsDelight.MOD_ID);

    /** The invisible thing a guest or player rides while sitting on a dining chair. */
    public static final DeferredHolder<EntityType<?>, EntityType<SeatEntity>> SEAT = ENTITIES.register("seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.1F).passengerAttachments(0.0F).noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(20).build("seat"));

    private ModEntities() {
    }
}
