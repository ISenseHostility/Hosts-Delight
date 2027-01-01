package hostsdelight.gametest;

import static hostsdelight.gametest.TestTools.assertValueEqual;

import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.registry.ModBlocks;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Pipes and machines of other mods ask the loader for the inventory of a block. */
public class PipeTests {
    private static final BlockPos TABLE = new BlockPos(10, 2, 10);

    @GameTest(template = "hostsdelight:arena", batch = "platform")
    public static void pipesServeDishesAndTakeGifts(GameTestHelper helper) {
        helper.setBlock(TABLE, ModBlocks.SUPPER_TABLE.get());
        SupperTableBlockEntity table = (SupperTableBlockEntity) helper.getBlockEntity(TABLE);
        for (Direction side : Direction.values()) {
            Storage<ItemVariant> plate = ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(TABLE), side);
            table.takeDish();
            helper.assertFalse(plate == null, "no inventory on side " + side);
            assertValueEqual(insert(plate, Items.STONE, 1), 0L, "stones that are served");
            assertValueEqual(insert(plate, Items.APPLE, 3), 1L, "apples that are served");
            helper.assertTrue(table.getDish().is(Items.APPLE) && table.getDish().getCount() == 1, "one apple should be on the plate");
            assertValueEqual(extract(plate, Items.APPLE, 64, true), 0L, "dishes that are taken");
            table.leaveGift(new ItemStack(Items.CARROT, 5));
            assertValueEqual(extract(plate, Items.CARROT, 64, false), 5L, "carrots that could be taken");
            assertValueEqual(extract(plate, Items.CARROT, 3, true), 3L, "carrots that are taken first");
            assertValueEqual(extract(plate, Items.CARROT, 64, true), 2L, "carrots that are taken last");
            helper.assertTrue(table.getDish().isEmpty(), "the plate should be empty now");
        }
        helper.succeed();
    }

    private static long insert(Storage<ItemVariant> plate, Item item, int amount) {
        try (Transaction transaction = Transaction.openOuter()) {
            long inserted = plate.insert(ItemVariant.of(item), amount, transaction);
            transaction.commit();
            return inserted;
        }
    }

    private static long extract(Storage<ItemVariant> plate, Item item, int amount, boolean forReal) {
        try (Transaction transaction = Transaction.openOuter()) {
            long extracted = plate.extract(ItemVariant.of(item), amount, transaction);
            if (forReal) {
                transaction.commit();
            }
            return extracted;
        }
    }
}
