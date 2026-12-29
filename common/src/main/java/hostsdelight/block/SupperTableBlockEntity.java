package hostsdelight.block;

import hostsdelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class SupperTableBlockEntity extends BlockEntity {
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
        if (level != null && !level.isClientSide) {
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
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!dish.isEmpty()) {
            tag.put("Dish", dish.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dish = tag.contains("Dish") ? ItemStack.parseOptional(registries, tag.getCompound("Dish")) : ItemStack.EMPTY;
        napkin = tag.contains("Napkin") ? DyeColor.byId(tag.getInt("Napkin")) : null;
    }

    /** The game ignores an update without anything in it, so an empty plate has to be spelled out. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        if (dish.isEmpty()) {
            tag.put("Dish", new CompoundTag());
        }
        if (napkin != null) {
            tag.putInt("Napkin", napkin.getId());
        }
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
