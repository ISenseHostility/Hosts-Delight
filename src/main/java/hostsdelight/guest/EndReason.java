package hostsdelight.guest;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum EndReason {
    /** Everyone ate and went home. */
    FINISHED(false),
    /** The host waited, but no one turned up. */
    NOBODY_CAME(false),
    DAWN(false),
    CANDLES_OUT(true),
    ATTACKED(true),
    INSULTED(true),
    NO_FOOD(true);

    private final boolean breaksTruce;

    EndReason(boolean breaksTruce) {
        this.breaksTruce = breaksTruce;
    }

    public boolean breaksTruce() {
        return breaksTruce;
    }

    public Component message(Object... args) {
        return Component.translatable("hostsdelight.dinner.end." + name().toLowerCase(Locale.ROOT), args);
    }
}
