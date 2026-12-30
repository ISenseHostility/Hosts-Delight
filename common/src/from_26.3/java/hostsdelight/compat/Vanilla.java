package hostsdelight.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.PushReaction;

/** What works in another way since Minecraft 26.3. */
public final class Vanilla {
    public static final PushReaction POPPED_BY_PISTONS = PushReaction.POPPED;

    public static final WoodType POPLAR = WoodType.POPLAR;
    public static final Block POPLAR_PLANKS = Blocks.POPLAR_PLANKS;

    /** All positions in a box, the closest ones first. */
    public static Iterable<BlockPos> around(BlockPos center, int reach, int height) {
        return BlockPos.withinClippedManhattan(center, reach, height, reach);
    }

    public static void swingArm(Mob mob) {
        mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
    }

    public static boolean canGrow(BonemealableBlock plant, LevelReader level, BlockPos pos, BlockState state) {
        return plant.isValidBonemealTarget(level, pos, state, BonemealSource.MOB);
    }

    public static void grow(BonemealableBlock plant, ServerLevel level, BlockPos pos, BlockState state) {
        plant.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.MOB);
    }

    public static boolean isEnderman(Entity entity) {
        return entity instanceof Enderman;
    }

    /** Whether it's an enderman with its mouth wide open. */
    public static boolean isStaring(Mob mob) {
        return mob instanceof Enderman enderman && enderman.isCreepy();
    }

    private Vanilla() {
    }
}
