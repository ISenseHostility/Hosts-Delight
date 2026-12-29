package hostsdelight.forge;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import java.util.HashMap;
import java.util.Map;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

public class ForgePlatform implements Platform {
    private static final Map<Registry<?>, DeferredRegister<?>> REGISTERS = new HashMap<>();

    /** Everything has to go through {@link #register} before this. */
    static void init(IEventBus modBus) {
        REGISTERS.values().forEach(register -> register.register(modBus));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory) {
        DeferredRegister<T> register = (DeferredRegister<T>) REGISTERS.computeIfAbsent(registry, key -> DeferredRegister.create(key.key(), HostsDelight.MOD_ID));
        return register.register(name, factory);
    }

    @Override
    public FoodProperties.Builder withEffect(FoodProperties.Builder food, Supplier<MobEffectInstance> effect) {
        return food.effect(effect, 1.0F);
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        return ForgeHooks.onBlockBreakEvent(level, player.gameMode.getGameModeForPlayer(), player, pos) != -1;
    }

    @Override
    public void tryToGrow(ServerLevel level, BlockPos pos, BlockState state, BlockState grown, float boost) {
        float speed = Crop.speed(state.getBlock(), level, pos) * boost;
        if (ForgeHooks.onCropsGrowPre(level, pos, state, level.random.nextInt((int) (25.0F / speed) + 1) == 0)) {
            level.setBlock(pos, grown, Block.UPDATE_CLIENTS);
            ForgeHooks.onCropsGrowPost(level, pos, state);
        }
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        return stack.getCraftingRemainingItem();
    }

    @Override
    public void finalizeSpawn(ServerLevel level, Mob mob, MobSpawnType reason, SpawnGroupData group) {
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, group, null);
    }

    /** Only here to reach the growing speed of crops, which the game keeps to itself. */
    private abstract static class Crop extends CropBlock {
        private Crop(Properties properties) {
            super(properties);
        }

        static float speed(Block crop, BlockGetter level, BlockPos pos) {
            return getGrowthSpeed(crop, level, pos);
        }
    }
}
