package hostsdelight.fabric;

import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.client.SupperTableRenderer;
import hostsdelight.entity.SeatEntity;
import hostsdelight.registry.ModBlockEntities;
import hostsdelight.registry.ModEntities;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Since Minecraft 26.4, renderers have a registry. Each goes by the ID of what it renders. */
final class FabricRenderers {
    static void register() {
        EntityRendererProvider<SeatEntity> seat = NoopRenderer::new;
        BlockEntityRendererProvider<SupperTableBlockEntity, SupperTableRenderer.State> table = SupperTableRenderer::new;
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.SEAT.get()), seat);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(ModBlockEntities.SUPPER_TABLE.get()), table);
    }

    private FabricRenderers() {
    }
}
