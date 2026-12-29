package hostsdelight.fabric;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

public class FabricPlatform implements Platform {
    @Override
    public <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory) {
        T entry = Registry.register(registry, HostsDelight.id(name), factory.get());
        return () -> entry;
    }

    @Override
    public FoodProperties.Builder withEffect(FoodProperties.Builder food, Supplier<MobEffectInstance> effect) {
        return food.effect(effect.get(), 1.0F);
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        return player.getMainHandItem().getItem().canAttackBlock(state, level, pos, player)
                && !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())
                && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, null);
    }

    @Override
    public void tryToGrow(ServerLevel level, BlockPos pos, BlockState state, BlockState grown, float boost) {
        float speed = Crop.speed(state.getBlock(), level, pos) * boost;
        if (level.random.nextInt((int) (25.0F / speed) + 1) == 0) {
            level.setBlock(pos, grown, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        return stack.getRecipeRemainder();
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
