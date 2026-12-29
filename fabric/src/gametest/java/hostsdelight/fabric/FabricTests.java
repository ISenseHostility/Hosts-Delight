package hostsdelight.fabric;

import hostsdelight.gametest.Tests;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public class FabricTests implements ModInitializer {
    @Override
    public void onInitialize() {
        Tests.registerFunctions((id, function) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, id, function));
        Tests.registerEnvironmentTypes((id, codec) -> Registry.register(BuiltInRegistries.TEST_ENVIRONMENT_DEFINITION_TYPE, id, codec));
    }
}
