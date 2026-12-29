package hostsdelight.fabric;

import com.mojang.serialization.Codec;
import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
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
    public <T> Attachment<T> attachment(String name, Codec<T> codec, T fallback, boolean keptOnDeath) {
        AttachmentType<T> type = AttachmentRegistry.create(HostsDelight.id(name), builder -> {
            builder.persistent(codec);
            if (keptOnDeath) {
                builder.copyOnDeath();
            }
        });
        return new Attachment<>() {
            @Override
            public T get(Entity entity) {
                return entity.getAttachedOrElse(type, fallback);
            }

            @Override
            public void set(Entity entity, T value) {
                entity.setAttached(type, value.equals(fallback) ? null : value);
            }
        };
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        return player.getMainHandItem().canDestroyBlock(state, level, pos, player)
                && !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())
                && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, null);
    }

    @Override
    public void tryToGrow(ServerLevel level, BlockPos pos, BlockState state, BlockState grown, float boost) {
        float speed = Crop.speed(state.getBlock(), level, pos) * boost;
        if (level.getRandom().nextInt((int) (25.0F / speed) + 1) == 0) {
            level.setBlock(pos, grown, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        ItemStackTemplate remainder = stack.getItem().getCraftingRemainder(stack);
        return remainder == null ? ItemStack.EMPTY : remainder.create();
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
