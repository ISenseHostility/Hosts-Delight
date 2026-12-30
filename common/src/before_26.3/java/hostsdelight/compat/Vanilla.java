package hostsdelight.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/** What works in another way since Minecraft 26.3. */
public final class Vanilla {
    public static final PushReaction POPPED_BY_PISTONS = PushReaction.DESTROY;

    /** Poplars only grow since Minecraft 26.3. */
    @Nullable
    public static final WoodType POPLAR = null;
    @Nullable
    public static final Block POPLAR_PLANKS = null;

    /** All positions in a box, the closest ones first. */
    public static Iterable<BlockPos> around(BlockPos center, int reach, int height) {
        return BlockPos.withinManhattan(center, reach, height, reach);
    }

    public static void swingArm(Mob mob) {
        mob.swing(InteractionHand.MAIN_HAND);
    }

    public static boolean canGrow(BonemealableBlock plant, LevelReader level, BlockPos pos, BlockState state) {
        return plant.isValidBonemealTarget(level, pos, state);
    }

    public static void grow(BonemealableBlock plant, ServerLevel level, BlockPos pos, BlockState state) {
        plant.performBonemeal(level, level.getRandom(), pos, state);
    }

    public static boolean isEnderman(Entity entity) {
        return entity instanceof EnderMan;
    }

    /** Whether it's an enderman with its mouth wide open. */
    public static boolean isStaring(Mob mob) {
        return mob instanceof EnderMan enderman && enderman.isCreepy();
    }

    private Vanilla() {
    }
}
