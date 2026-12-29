package hostsdelight.neoforge;

import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import hostsdelight.client.GuestbookScreen;
import hostsdelight.network.OpenGuestbookPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

@Mod(HostsDelight.MOD_ID)
public class HostsDelightNeoForge {
    public HostsDelightNeoForge(IEventBus modBus, ModContainer container) {
        HostsDelight.register();
        NeoForgePlatform.init(modBus);
        modBus.addListener(HostsDelightNeoForge::registerDataMap);
        modBus.addListener(HostsDelightNeoForge::registerPayload);
        container.registerConfig(ModConfig.Type.COMMON, config());
    }

    private static void registerDataMap(RegisterDataMapTypesEvent event) {
        event.register(NeoForgePlatform.SOUVENIRS);
    }

    private static void registerPayload(RegisterPayloadHandlersEvent event) {
        // The screen is only touched when a packet arrives, which never happens on a dedicated server.
        event.registrar("1").playToClient(OpenGuestbookPayload.TYPE, OpenGuestbookPayload.STREAM_CODEC, (payload, context) -> GuestbookScreen.open(payload));
    }

    private static ModConfigSpec config() {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        for (HostsConfig.Option<?> option : HostsConfig.OPTIONS) {
            builder.comment(option.comment);
            option.readFrom(option.fallback instanceof Integer
                    ? builder.defineInRange(option.key, option.fallback.intValue(), option.min.intValue(), option.max.intValue())
                    : builder.defineInRange(option.key, option.fallback.doubleValue(), option.min.doubleValue(), option.max.doubleValue()));
        }
        return builder.build();
    }
}
