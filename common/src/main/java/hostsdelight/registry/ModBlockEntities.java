package hostsdelight.registry;

import hostsdelight.Platform;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.SupperTableBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final Supplier<BlockEntityType<SupperTableBlockEntity>> SUPPER_TABLE = Platform.INSTANCE.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "supper_table",
            () -> BlockEntityType.Builder.of(SupperTableBlockEntity::new, ModBlocks.SUPPER_TABLES.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));

    public static final Supplier<BlockEntityType<CandelabraBlockEntity>> CANDELABRA = Platform.INSTANCE.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "candelabra",
            () -> BlockEntityType.Builder.of(CandelabraBlockEntity::new, ModBlocks.CANDELABRA.get()).build(null));

    public static void register() {
    }

    private ModBlockEntities() {
    }
}
