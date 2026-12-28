package hostsdelight;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HostsConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue TRUCE_RADIUS;
    public static final ModConfigSpec.IntValue INVITE_RANGE;
    public static final ModConfigSpec.IntValue MAX_GUESTS;
    public static final ModConfigSpec.IntValue CANDLE_SECONDS;
    public static final ModConfigSpec.IntValue PATIENCE_SECONDS;
    public static final ModConfigSpec.DoubleValue QUARREL_CHANCE;
    public static final ModConfigSpec.IntValue VISITS_TO_BECOME_REGULAR;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        TRUCE_RADIUS = builder
                .comment("How many blocks from the candelabra the truce reaches. Tables and chairs outside it are not part of the dinner.")
                .defineInRange("truceRadius", 8, 3, 16);
        INVITE_RANGE = builder
                .comment("How many blocks away a mob can be and still hear the dinner bell.")
                .defineInRange("inviteRange", 48, 8, 96);
        MAX_GUESTS = builder
                .comment("The most guests one dinner can hold at a time.")
                .defineInRange("maxGuests", 8, 1, 32);
        CANDLE_SECONDS = builder
                .comment("How long a fresh set of candles burns, in seconds.")
                .defineInRange("candleSeconds", 300, 30, 3600);
        PATIENCE_SECONDS = builder
                .comment("How long a dinner waits for another guest before it ends, in seconds.")
                .defineInRange("patienceSeconds", 60, 10, 600);
        QUARREL_CHANCE = builder
                .comment("Chance that a skeleton and a creeper seated side by side start a fight.")
                .defineInRange("quarrelChance", 0.35, 0.0, 1.0);
        VISITS_TO_BECOME_REGULAR = builder
                .comment("On how many different nights a guest has to eat with the same host to become a regular.")
                .defineInRange("visitsToBecomeRegular", 3, 1, 100);
        SPEC = builder.build();
    }

    private HostsConfig() {
    }
}
