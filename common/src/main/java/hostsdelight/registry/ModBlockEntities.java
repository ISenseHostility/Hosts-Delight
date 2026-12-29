package hostsdelight.registry;

import hostsdelight.Platform;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.SupperTableBlockEntity;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final Supplier<BlockEntityType<SupperTableBlockEntity>> SUPPER_TABLE = Platform.INSTANCE.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "supper_table",
            () -> new BlockEntityType<>(SupperTableBlockEntity::new, ModBlocks.SUPPER_TABLES.values().stream().map(Supplier::get).collect(Collectors.toSet())));

    public static final Supplier<BlockEntityType<CandelabraBlockEntity>> CANDELABRA = Platform.INSTANCE.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "candelabra",
            () -> new BlockEntityType<>(CandelabraBlockEntity::new, Set.of(ModBlocks.CANDELABRA.get())));

    public static void register() {
    }

    private ModBlockEntities() {
    }
}
