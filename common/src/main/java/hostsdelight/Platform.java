package hostsdelight;

import java.util.ServiceLoader;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** What the game leaves up to the mod loader. Each loader has one implementation, found through META-INF/services. */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst().orElseThrow();

    /** Registers something under this mod's ID. The result can't be used until registration is done. */
    <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory);

    /** Has a food always give this effect. On Forge, effects do not exist yet when the food is made. */
    FoodProperties.Builder withEffect(FoodProperties.Builder food, Supplier<MobEffectInstance> effect);

    /** Whether this player may break this block, also according to mods that protect it. */
    boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state);

    /** Gives a crop one chance to become {@code grown}, which is {@code boost} times what other crops get in its place. */
    void tryToGrow(ServerLevel level, BlockPos pos, BlockState state, BlockState grown, float boost);

    /** The bowl or bottle that using up one of this item leaves behind. */
    ItemStack craftingRemainder(ItemStack stack);

    default void finalizeSpawn(ServerLevel level, Mob mob, MobSpawnType reason, SpawnGroupData group) {
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, group, null);
    }
}
