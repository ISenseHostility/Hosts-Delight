package hostsdelight;

import com.mojang.serialization.Codec;
import hostsdelight.guest.Souvenirs;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;

/** What the game leaves up to the mod loader. Each loader has one implementation, found through META-INF/services. */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst().orElseThrow();

    /** Registers something under this mod's ID. The result can't be used until registration is done. */
    <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory);

    /**
     * Something to remember about entities, saved along with them.
     *
     * @param fallback    what entities start with. It is never saved.
     * @param keptOnDeath whether players still have it after respawning
     */
    <T> Attachment<T> attachment(String name, Codec<T> codec, T fallback, boolean keptOnDeath);

    interface Attachment<T> {
        T get(Entity entity);

        void set(Entity entity, T value);
    }

    /** Whether this player may break this block, also according to mods that protect it. */
    boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state);

    /** Gives a crop one chance to become {@code grown}, which is {@code boost} times what other crops get in its place. */
    void tryToGrow(ServerLevel level, BlockPos pos, BlockState state, BlockState grown, float boost);

    /** The bowl or bottle that using up one of this item leaves behind. */
    ItemStack craftingRemainder(ItemStack stack);

    @SuppressWarnings("deprecation") // NeoForge has its own way of doing this.
    default void finalizeSpawn(ServerLevel level, Mob mob, EntitySpawnReason reason, SpawnGroupData group) {
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, group);
    }

    /** The souvenirs that endermen can bring from each biome. */
    default Map<ResourceKey<Biome>, Souvenirs> souvenirs(MinecraftServer server) {
        return Souvenirs.readAll(server);
    }
}
