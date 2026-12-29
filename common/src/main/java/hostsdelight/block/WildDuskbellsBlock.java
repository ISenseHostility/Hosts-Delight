package hostsdelight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import vectorwing.farmersdelight.common.block.WildCropBlock;

public class WildDuskbellsBlock extends WildCropBlock {
    public WildDuskbellsBlock(Properties properties) {
        super(MobEffects.NIGHT_VISION, 6, properties);
    }

    /** Not left to Farmer's Delight, as wild crops don't grow on grass in its NeoForge ports for 26.1 and 26.2. */
    @Override
    public boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND);
    }
}
