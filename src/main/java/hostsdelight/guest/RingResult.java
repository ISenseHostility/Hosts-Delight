package hostsdelight.guest;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What happens when someone rings the dinner bell. */
public enum RingResult {
    STARTED, PEACEFUL, NOT_NIGHT, NO_CANDLES, ALREADY_SERVING, NO_DISHES;

    public Component message() {
        return Component.translatable("hostsdelight.bell." + name().toLowerCase(Locale.ROOT));
    }
}
