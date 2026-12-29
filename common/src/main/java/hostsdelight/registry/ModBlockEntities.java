package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.SupperTableBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HostsDelight.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SupperTableBlockEntity>> SUPPER_TABLE = BLOCK_ENTITIES.register("supper_table",
            () -> BlockEntityType.Builder.of(SupperTableBlockEntity::new, ModBlocks.SUPPER_TABLES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CandelabraBlockEntity>> CANDELABRA = BLOCK_ENTITIES.register("candelabra",
            () -> BlockEntityType.Builder.of(CandelabraBlockEntity::new, ModBlocks.CANDELABRA.get()).build(null));

    private ModBlockEntities() {
    }
}
