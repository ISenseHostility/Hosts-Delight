package hostsdelight.block;

import hostsdelight.compat.SyncedBlockEntity;
import hostsdelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class SupperTableBlockEntity extends SyncedBlockEntity {
    private ItemStack dish = ItemStack.EMPTY;
    /** The napkin of the regular this place is kept for. The dinner lays it anew after a reload, so it is not saved. */
    @Nullable
    private DyeColor napkin;

    public SupperTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUPPER_TABLE.get(), pos, state);
    }

    public ItemStack getDish() {
        return dish;
    }

    public ItemStack takeDish() {
        ItemStack taken = dish;
        setDish(ItemStack.EMPTY);
        return taken;
    }

    public void setDish(ItemStack stack) {
        dish = stack;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState().setValue(SupperTableBlock.SET, !dish.isEmpty());
            level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS);
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    public DyeColor getNapkin() {
        return napkin;
    }

    public void setNapkin(@Nullable DyeColor color) {
        if (napkin != color) {
            napkin = color;
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!dish.isEmpty()) {
            output.store("Dish", ItemStack.CODEC, dish);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        dish = input.read("Dish", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        napkin = input.read("Napkin", DyeColor.CODEC).orElse(null);
    }

    /** The game ignores an update without anything in it, so an empty plate has to be spelled out. */
    @Override
    protected void addToUpdate(CompoundTag tag) {
        tag.putBoolean("Empty", dish.isEmpty());
        tag.storeNullable("Napkin", DyeColor.CODEC, napkin);
    }

    /** The dish falls off when the table goes. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), dish);
        }
    }
}
