package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.CandelabraBlock;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.DinnerBellBlock;
import hostsdelight.block.DuskbellBlock;
import hostsdelight.block.SupperTableBlock;
import hostsdelight.block.WildDuskbellsBlock;
import hostsdelight.block.Wood;
import hostsdelight.compat.Sounds;
import hostsdelight.compat.Vanilla;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
    public static final Map<Wood, Supplier<SupperTableBlock>> SUPPER_TABLES = Wood.each(wood ->
            register(wood.prefix("supper_table"), SupperTableBlock::new, wood.furniture(2.0F)));
    public static final Supplier<SupperTableBlock> SUPPER_TABLE = SUPPER_TABLES.get(Wood.OAK);

    public static final Map<Wood, Supplier<DiningChairBlock>> DINING_CHAIRS = Wood.each(wood ->
            register(wood.prefix("dining_chair"), DiningChairBlock::new, wood.furniture(1.5F)));
    public static final Supplier<DiningChairBlock> DINING_CHAIR = DINING_CHAIRS.get(Wood.OAK);

    public static final Supplier<CandelabraBlock> CANDELABRA = register("candelabra", CandelabraBlock::new,
            Sounds.lantern(BlockBehaviour.Properties.of()).mapColor(MapColor.COLOR_ORANGE).strength(1.0F).noOcclusion()
                    .lightLevel(state -> state.getValue(CandelabraBlock.LIT) ? 14 : 0).pushReaction(Vanilla.POPPED_BY_PISTONS));

    public static final Supplier<DinnerBellBlock> DINNER_BELL = register("dinner_bell", DinnerBellBlock::new,
            Sounds.anvil(BlockBehaviour.Properties.of()).mapColor(MapColor.GOLD).strength(1.0F).noOcclusion()
                    .pushReaction(Vanilla.POPPED_BY_PISTONS));

    public static final Supplier<DuskbellBlock> DUSKBELLS = register("duskbells", DuskbellBlock::new,
            Sounds.crop(BlockBehaviour.Properties.of()).mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak()
                    .lightLevel(state -> state.getValue(DuskbellBlock.OPEN) ? DuskbellBlock.LIGHT : 0).pushReaction(Vanilla.POPPED_BY_PISTONS));

    public static final Supplier<WildDuskbellsBlock> WILD_DUSKBELLS = register("wild_duskbells",
            WildDuskbellsBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.TALL_GRASS));

    private static <T extends Block> Supplier<T> register(String name, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        return Platform.INSTANCE.register(BuiltInRegistries.BLOCK, name, () -> factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, HostsDelight.id(name)))));
    }

    public static void register() {
    }

    private ModBlocks() {
    }
}
