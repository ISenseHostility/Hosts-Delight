package hostsdelight.fabric;

import com.mojang.logging.LogUtils;
import hostsdelight.HostsConfig;
import hostsdelight.HostsDelight;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import org.slf4j.Logger;

/** Fabric has no config files of its own. This reads and writes the same file as NeoForge does, comments included. */
final class FabricConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(HostsDelight.MOD_ID + "-common.toml");
    private static final int CHECK_INTERVAL = 40;

    private static FileTime lastModified;

    /** Changes to the file count right away, also while playing. */
    static void reloadIfChanged(MinecraftServer server) {
        if (server.getTickCount() % CHECK_INTERVAL == 0 && !modified().equals(lastModified)) {
            load();
        }
    }

    static void load() {
        Map<String, String> found = read();
        List<String> lines = new ArrayList<>();
        boolean correct = true;
        for (HostsConfig.Option<?> option : HostsConfig.OPTIONS) {
            String text = found.remove(option.key);
            Number value = parse(option, text);
            if (text != null && !text.equals(value.toString())) {
                LOGGER.warn("{} in {} was {}, which is now {}", option.key, FILE.getFileName(), text, value);
            }
            correct &= value.toString().equals(text);
            option.readFrom(() -> value);
            lines.add("#" + option.comment);
            lines.add("# Default: " + option.fallback);
            lines.add("# Range: " + option.min + " ~ " + option.max);
            lines.add(option.key + " = " + value);
        }
        if (!correct || !found.isEmpty()) {
            write(lines);
        }
        lastModified = modified();
    }

    /** The closest allowed value to what the file says, or the default if it says nothing useful. */
    private static Number parse(HostsConfig.Option<?> option, String text) {
        if (text == null) {
            return option.fallback;
        }
        try {
            double value = Mth.clamp(Double.parseDouble(text), option.min.doubleValue(), option.max.doubleValue());
            if (option.fallback instanceof Integer) {
                return (int) value;
            }
            return value;
        } catch (NumberFormatException exception) {
            return option.fallback;
        }
    }

    private static Map<String, String> read() {
        Map<String, String> found = new HashMap<>();
        try {
            for (String line : Files.exists(FILE) ? Files.readAllLines(FILE) : List.<String>of()) {
                String[] option = line.split("#", 2)[0].split("=", 2);
                if (option.length == 2) {
                    found.put(option[0].trim(), option[1].trim());
                }
            }
        } catch (IOException exception) {
            LOGGER.error("Could not read {}", FILE, exception);
        }
        return found;
    }

    private static void write(List<String> lines) {
        try {
            Files.createDirectories(FILE.getParent());
            Files.write(FILE, lines);
        } catch (IOException exception) {
            LOGGER.error("Could not write {}", FILE, exception);
        }
    }

    private static FileTime modified() {
        try {
            return Files.getLastModifiedTime(FILE);
        } catch (IOException exception) {
            return FileTime.fromMillis(0L);
        }
    }

    private FabricConfig() {
    }
}
