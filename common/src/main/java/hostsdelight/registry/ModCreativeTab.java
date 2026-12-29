package hostsdelight.registry;

import hostsdelight.Platform;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;

public final class ModCreativeTab {
    // Both loaders move the tab to a page of its own.
    public static final Supplier<CreativeModeTab> MAIN = Platform.INSTANCE.register(BuiltInRegistries.CREATIVE_MODE_TAB, "main",
            () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.hostsdelight"))
                    .icon(() -> ModItems.DINNER_BELL.get().getDefaultInstance())
                    .displayItems((parameters, output) -> ModItems.ALL.forEach(item -> output.accept(item.get())))
                    .build());

    public static void register() {
    }

    private ModCreativeTab() {
    }
}
