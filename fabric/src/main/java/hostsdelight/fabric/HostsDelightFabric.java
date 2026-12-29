package hostsdelight.fabric;

import hostsdelight.HostsDelight;
import hostsdelight.network.OpenGuestbookPayload;
import hostsdelight.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.GenerationStep;

public class HostsDelightFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricConfig.load();
        HostsDelight.register();
        PayloadTypeRegistry.playS2C().register(OpenGuestbookPayload.TYPE, OpenGuestbookPayload.STREAM_CODEC);
        ServerTickEvents.END_SERVER_TICK.register(FabricConfig::reloadIfChanged);

        BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, HostsDelight.id("has_wild_duskbells"))),
                GenerationStep.Decoration.VEGETAL_DECORATION, ResourceKey.create(Registries.PLACED_FEATURE, HostsDelight.id("patch_wild_duskbells")));

        CompostingChanceRegistry.INSTANCE.add(ModItems.DUSKBELL_SEEDS.get(), 0.3F);
        CompostingChanceRegistry.INSTANCE.add(ModItems.DUSKBELL.get(), 0.65F);
        CompostingChanceRegistry.INSTANCE.add(ModItems.WILD_DUSKBELLS.get(), 0.65F);
    }
}
