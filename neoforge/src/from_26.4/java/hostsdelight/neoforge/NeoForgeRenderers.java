package hostsdelight.neoforge;

import hostsdelight.HostsDelight;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.client.SupperTableRenderer;
import hostsdelight.entity.SeatEntity;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Since Minecraft 26.4, renderers have a registry. Each goes by the ID of what it renders. */
final class NeoForgeRenderers {
    static void register(IEventBus modBus) {
        DeferredRegister<EntityRendererProvider<?>> entities = DeferredRegister.create(ClientRegistries.ENTITY_RENDERER, HostsDelight.MOD_ID);
        entities.<EntityRendererProvider<SeatEntity>>register("seat", () -> NoopRenderer::new);
        entities.register(modBus);
        DeferredRegister<BlockEntityRendererProvider<?, ?>> blockEntities = DeferredRegister.create(ClientRegistries.BLOCK_ENTITY_RENDERER, HostsDelight.MOD_ID);
        blockEntities.<BlockEntityRendererProvider<SupperTableBlockEntity, SupperTableRenderer.State>>register("supper_table", () -> SupperTableRenderer::new);
        blockEntities.register(modBus);
    }

    private NeoForgeRenderers() {
    }
}
