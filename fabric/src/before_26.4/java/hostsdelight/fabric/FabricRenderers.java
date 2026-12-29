package hostsdelight.fabric;

import hostsdelight.client.SupperTableRenderer;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;

final class FabricRenderers {
    static void register() {
        EntityRendererRegistry.register(ModEntities.SEAT.get(), NoopRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.SUPPER_TABLE.get(), SupperTableRenderer::new);
    }

    private FabricRenderers() {
    }
}
