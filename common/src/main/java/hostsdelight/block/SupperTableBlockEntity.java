package hostsdelight.block;

import hostsdelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** One plate. Hoppers and the like can serve a dish on it, and take away what a guest left. They never take the food itself. */
public class SupperTableBlockEntity extends BlockEntity implements WorldlyContainer {
    private static final int[] PLATE = {0};

    private ItemStack dish = ItemStack.EMPTY;
    /** Whether a guest left what is on the plate, rather than someone having served it. */
    private boolean gift;
    /** The last gift that was taken, and when. Pipes may take things only to try, and put them back in the same tick. */
    private ItemStack lastGift = ItemStack.EMPTY;
    private long lastGiftAt;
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

    /** Serves a dish, or clears the plate. */
    public void setDish(ItemStack stack) {
        put(stack, false);
    }

    /** Puts down something from a guest. */
    public void leaveGift(ItemStack stack) {
        put(stack, true);
    }

    public boolean hasGift() {
        return gift && !dish.isEmpty();
    }

    private void put(ItemStack stack, boolean fromGuest) {
        if (hasGift()) {
            rememberGift();
        }
        dish = stack;
        gift = fromGuest;
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState().setValue(SupperTableBlock.SET, !dish.isEmpty());
            level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS);
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private void rememberGift() {
        if (level != null) {
            lastGift = dish.copy();
            lastGiftAt = level.getGameTime();
        }
    }

    // ---- For hoppers, droppers and pipes ----

    /** There is no room for a plate under a candelabra or a bell. */
    boolean isCovered() {
        return level != null && !level.getBlockState(worldPosition.above()).isAir();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return dish.isEmpty() && SupperTableBlock.isServable(stack) && !isCovered();
    }

    /** Hoppers that have no room try again every tick, so they are told off before they touch anything. */
    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack) {
        return hasGift() && target.hasAnyMatching(other -> other.isEmpty() || ItemStack.isSameItemSameComponents(other, stack) && other.getCount() < other.getMaxStackSize());
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return PLATE;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return hasGift();
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    /** A plate is for one guest. Gifts can be more than one of something, but nobody can add to them. */
    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return dish.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return dish;
    }

    /** Takes it from the stack itself, not from a copy: a hopper that changes its mind puts the count back on the stack it has seen. */
    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (hasGift()) {
            rememberGift();
        }
        ItemStack taken = dish.split(amount);
        if (!taken.isEmpty()) {
            put(dish.isEmpty() ? ItemStack.EMPTY : dish, gift);
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return takeDish();
    }

    /** What was a gift is still one when a pipe takes a part of it, or puts it back. */
    @Override
    public void setItem(int slot, ItemStack stack) {
        boolean putBack = level != null && lastGiftAt == level.getGameTime() && ItemStack.isSameItemSameComponents(stack, lastGift);
        put(stack, hasGift() && ItemStack.isSameItemSameComponents(stack, dish) || dish.isEmpty() && putBack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        takeDish();
    }

    // ---- Napkins ----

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
        if (hasGift()) {
            tag.putBoolean("Gift", true);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dish = tag.contains("Dish") ? ItemStack.parseOptional(registries, tag.getCompound("Dish")) : ItemStack.EMPTY;
        gift = tag.getBoolean("Gift");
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
