package hostsdelight.item;

import hostsdelight.Platform;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A creeper's thanks: blows a tidy 3x3x3 hole in the wall, drops every block, and hurts no one. */
public class ContainedBurpItem extends Item {
    /** Anything as tough as obsidian stays put. */
    private static final float TOUGHEST = 1000.0F;

    public ContainedBurpItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        BlockPos center = context.getClickedPos().relative(context.getClickedFace().getOpposite());
        boolean brokeAny = false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (canBreak(level, player, pos)) {
                brokeAny |= level.destroyBlock(pos, true, player);
            }
        }
        if (!brokeAny) {
            return InteractionResult.FAIL;
        }
        Vec3 middle = Vec3.atCenterOf(center);
        level.sendParticles(ParticleTypes.EXPLOSION, middle.x, middle.y, middle.z, 6, 0.8, 0.8, 0.8, 0.0);
        level.playSound(null, center, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 2.0F, 0.5F);
        level.playSound(null, center, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.6F, 1.4F);
        player.getCooldowns().addCooldown(this, 10);
        if (!player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    private static boolean canBreak(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.hasBlockEntity() && !state.liquid()
                && state.getDestroySpeed(level, pos) >= 0.0F && state.getBlock().getExplosionResistance() < TOUGHEST
                && player.mayBuild() && level.mayInteract(player, pos)
                && Platform.INSTANCE.mayBreak(level, player, pos.immutable(), state);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.hostsdelight.contained_burp.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
