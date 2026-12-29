package hostsdelight.neoforge;

import hostsdelight.HostsDelight;
import hostsdelight.gametest.Tests;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = HostsDelight.MOD_ID)
public class NeoForgeTests {
    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> Tests.registerFunctions(registry::register));
        event.register(Registries.TEST_ENVIRONMENT_DEFINITION_TYPE, registry -> Tests.registerEnvironmentTypes(registry::register));
    }
}
