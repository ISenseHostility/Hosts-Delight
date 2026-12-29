package hostsdelight.compat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class Screens {
    public static void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    private Screens() {
    }
}
