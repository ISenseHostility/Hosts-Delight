package hostsdelight.forge;

import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import hostsdelight.network.OpenGuestbookPayload;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.event.EventNetworkChannel;

@Mod(HostsDelight.MOD_ID)
public class HostsDelightForge {
    private static final String NETWORK_VERSION = "1";

    /** Common code sends the packet itself. This tells players without this mod why they can't join, and lets the client listen. */
    static final EventNetworkChannel GUESTBOOK = NetworkRegistry.newEventChannel(OpenGuestbookPayload.ID, () -> NETWORK_VERSION, NETWORK_VERSION::equals, NETWORK_VERSION::equals);

    @SuppressWarnings("removal") // The replacements are missing from NeoForge and from older versions of Forge.
    public HostsDelightForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        HostsDelight.register();
        ForgePlatform.init(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(HostsDelight::setup));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, config());
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HostsDelightForgeClient.init(modBus));
    }

    private static ForgeConfigSpec config() {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        for (HostsConfig.Option<?> option : HostsConfig.OPTIONS) {
            builder.comment(option.comment, " Default: " + option.fallback);
            option.readFrom(option.fallback instanceof Integer
                    ? builder.defineInRange(option.key, option.fallback.intValue(), option.min.intValue(), option.max.intValue())
                    : builder.defineInRange(option.key, option.fallback.doubleValue(), option.min.doubleValue(), option.max.doubleValue()));
        }
        return builder.build();
    }
}
