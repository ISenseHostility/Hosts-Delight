package hostsdelight;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** The options in config/hostsdelight-common.toml. Reading and writing that file is up to the mod loader. */
public final class HostsConfig {
    public static final List<Option<?>> OPTIONS = new ArrayList<>();

    public static final Option<Integer> TRUCE_RADIUS = whole("truceRadius", 8, 3, 16,
            "How many blocks from the candelabra the truce reaches. Tables and chairs outside it are not part of the dinner.");
    public static final Option<Integer> INVITE_RANGE = whole("inviteRange", 48, 8, 96,
            "How many blocks away a mob can be and still hear the dinner bell.");
    public static final Option<Integer> MAX_GUESTS = whole("maxGuests", 8, 1, 32,
            "The most guests one dinner can hold at a time.");
    public static final Option<Integer> CANDLE_SECONDS = whole("candleSeconds", 300, 30, 3600,
            "How long a fresh set of candles burns, in seconds.");
    public static final Option<Integer> PATIENCE_SECONDS = whole("patienceSeconds", 60, 10, 600,
            "How long a dinner waits for another guest before it ends, in seconds.");
    public static final Option<Double> QUARREL_CHANCE = decimal("quarrelChance", 0.35, 0.0, 1.0,
            "Chance that a skeleton and a creeper seated side by side start a fight.");
    public static final Option<Integer> VISITS_TO_BECOME_REGULAR = whole("visitsToBecomeRegular", 3, 1, 100,
            "On how many different nights a guest has to eat with the same host to become a regular.");

    private static Option<Integer> whole(String key, int fallback, int min, int max, String comment) {
        return add(new Option<>(key, comment, fallback, min, max, Number::intValue));
    }

    private static Option<Double> decimal(String key, double fallback, double min, double max, String comment) {
        return add(new Option<>(key, comment, fallback, min, max, Number::doubleValue));
    }

    private static <T extends Number> Option<T> add(Option<T> option) {
        OPTIONS.add(option);
        return option;
    }

    public static final class Option<T extends Number> implements Supplier<T> {
        public final String key;
        public final String comment;
        public final T fallback;
        public final T min;
        public final T max;
        private final Function<Number, T> type;
        private Supplier<? extends Number> source;

        private Option(String key, String comment, T fallback, T min, T max, Function<Number, T> type) {
            this.key = key;
            this.comment = comment;
            this.fallback = fallback;
            this.min = min;
            this.max = max;
            this.type = type;
            source = () -> fallback;
        }

        @Override
        public T get() {
            return type.apply(source.get());
        }

        /** Lets the mod loader say where the value comes from. */
        public void readFrom(Supplier<? extends Number> newSource) {
            source = newSource;
        }

        /** Changes the value until the game restarts, without touching the file. */
        public void set(T value) {
            source = () -> value;
        }
    }

    private HostsConfig() {
    }
}
