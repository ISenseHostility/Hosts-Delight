package hostsdelight.neoforge;

import hostsdelight.client.SupperTableRenderer;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class NeoForgeRenderers {
    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.SUPPER_TABLE.get(), SupperTableRenderer::new);
        });
    }

    private NeoForgeRenderers() {
    }
}
