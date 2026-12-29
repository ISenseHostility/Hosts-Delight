package hostsdelight.neoforge;

import net.neoforged.fml.config.ModConfig;

/** The kind of config that each game has for itself, and that isn't sent to anyone. */
final class ConfigType {
    static final ModConfig.Type LOCAL = ModConfig.Type.COMMON;

    private ConfigType() {
    }
}
