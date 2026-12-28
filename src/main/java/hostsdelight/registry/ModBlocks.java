package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.DinnerBellBlock;
import hostsdelight.block.DuskbellBlock;
import hostsdelight.block.SupperTableBlock;
import hostsdelight.block.Wood;
import java.util.Map;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import vectorwing.farmersdelight.common.block.WildCropBlock;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HostsDelight.MOD_ID);

    public static final Map<Wood, DeferredBlock<SupperTableBlock>> SUPPER_TABLES = Wood.each(wood ->
            BLOCKS.registerBlock(wood.prefix("supper_table"), SupperTableBlock::new, wood.furniture(2.0F)));
    public static final DeferredBlock<SupperTableBlock> SUPPER_TABLE = SUPPER_TABLES.get(Wood.OAK);

    public static final Map<Wood, DeferredBlock<DiningChairBlock>> DINING_CHAIRS = Wood.each(wood ->
            BLOCKS.registerBlock(wood.prefix("dining_chair"), DiningChairBlock::new, wood.furniture(1.5F)));
    public static final DeferredBlock<DiningChairBlock> DINING_CHAIR = DINING_CHAIRS.get(Wood.OAK);

    public static final DeferredBlock<CandelabraBlock> CANDELABRA = BLOCKS.registerBlock("candelabra", CandelabraBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.LANTERN).noOcclusion()
                    .lightLevel(state -> state.getValue(CandelabraBlock.LIT) ? 14 : 0).pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<DinnerBellBlock> DINNER_BELL = BLOCKS.registerBlock("dinner_bell", DinnerBellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.0F).sound(SoundType.ANVIL).noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<DuskbellBlock> DUSKBELLS = BLOCKS.registerBlock("duskbells", DuskbellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak().sound(SoundType.CROP)
                    .lightLevel(state -> state.getValue(DuskbellBlock.OPEN) ? DuskbellBlock.LIGHT : 0).pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<WildCropBlock> WILD_DUSKBELLS = BLOCKS.registerBlock("wild_duskbells",
            properties -> new WildCropBlock(MobEffects.NIGHT_VISION, 6, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.TALL_GRASS));

    private ModBlocks() {
    }
}
