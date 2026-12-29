package hostsdelight.registry;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

/** Something to remember about entities, saved along with them. {@code EntityMixin} gives every entity room for these. */
public final class Attachment<T> {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final String name;
    private final Codec<T> codec;
    private final T fallback;
    private final boolean keptOnDeath;

    /**
     * @param fallback    what entities start with. It is never saved.
     * @param keptOnDeath whether players still have it after respawning
     */
    Attachment(String name, Codec<T> codec, T fallback, boolean keptOnDeath) {
        this.name = name;
        this.codec = codec;
        this.fallback = fallback;
        this.keptOnDeath = keptOnDeath;
    }

    public interface Holder {
        Map<Attachment<?>, Object> hostsdelight$attachments();
    }

    private static Map<Attachment<?>, Object> on(Entity entity) {
        return ((Holder) entity).hostsdelight$attachments();
    }

    @SuppressWarnings("unchecked") // Only set puts them there.
    public T get(Entity entity) {
        return (T) on(entity).getOrDefault(this, fallback);
    }

    public void set(Entity entity, T value) {
        if (value.equals(fallback)) {
            on(entity).remove(this);
        } else {
            on(entity).put(this, value);
        }
    }

    public void save(Entity entity, CompoundTag tag) {
        if (on(entity).containsKey(this)) {
            codec.encodeStart(NbtOps.INSTANCE, get(entity)).resultOrPartial(LOGGER::error).ifPresent(value -> tag.put(name, value));
        }
    }

    public void load(Entity entity, CompoundTag tag) {
        if (tag.contains(name)) {
            codec.parse(NbtOps.INSTANCE, tag.get(name)).resultOrPartial(LOGGER::error).ifPresent(value -> set(entity, value));
        }
    }

    /** For players, who get a new entity when they respawn or come back from the End. */
    public void copy(Entity from, Entity to, boolean died) {
        if (!died || keptOnDeath) {
            set(to, get(from));
        }
    }
}
