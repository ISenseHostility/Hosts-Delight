package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.DinnerBellBlock;
import hostsdelight.block.SupperTableBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HostsDelight.MOD_ID);

    public static final DeferredBlock<SupperTableBlock> SUPPER_TABLE = BLOCKS.registerBlock("supper_table", SupperTableBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion());

    public static final DeferredBlock<DiningChairBlock> DINING_CHAIR = BLOCKS.registerBlock("dining_chair", DiningChairBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion());

    public static final DeferredBlock<CandelabraBlock> CANDELABRA = BLOCKS.registerBlock("candelabra", CandelabraBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.LANTERN).noOcclusion()
                    .lightLevel(state -> state.getValue(CandelabraBlock.LIT) ? 14 : 0).pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<DinnerBellBlock> DINNER_BELL = BLOCKS.registerBlock("dinner_bell", DinnerBellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.0F).sound(SoundType.ANVIL).noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    private ModBlocks() {
    }
}
