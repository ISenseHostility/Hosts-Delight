package hostsdelight.gametest;

import static hostsdelight.gametest.TestTools.assertValueEqual;

import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

/** Pipes and machines of other mods ask the loader for the inventory of a block. */
public class PipeTests {
    private static final BlockPos TABLE = new BlockPos(10, 2, 10);

    @GameTest(template = "hostsdelight:arena", batch = "platform")
    public static void pipesServeDishesAndTakeGifts(GameTestHelper helper) {
        helper.setBlock(TABLE, ModBlocks.SUPPER_TABLE.get());
        SupperTableBlockEntity table = (SupperTableBlockEntity) helper.getBlockEntity(TABLE);
        for (Direction side : Direction.values()) {
            IItemHandler plate = table.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
            table.takeDish();
            helper.assertFalse(plate == null, "no inventory on side " + side);
            assertValueEqual(plate.insertItem(0, new ItemStack(Items.STONE), false).getCount(), 1, "stones that are not served");
            assertValueEqual(plate.insertItem(0, new ItemStack(Items.APPLE, 3), false).getCount(), 2, "apples that are left");
            helper.assertTrue(table.getDish().is(Items.APPLE) && table.getDish().getCount() == 1, "one apple should be on the plate");
            helper.assertTrue(plate.extractItem(0, 64, false).isEmpty(), "a dish stays on the table");
            table.leaveGift(new ItemStack(Items.CARROT, 5));
            assertValueEqual(plate.extractItem(0, 64, true).getCount(), 5, "carrots that could be taken");
            assertValueEqual(plate.extractItem(0, 3, false).getCount(), 3, "carrots that are taken first");
            assertValueEqual(plate.extractItem(0, 64, false).getCount(), 2, "carrots that are taken last");
            helper.assertTrue(table.getDish().isEmpty(), "the plate should be empty now");
        }
        helper.succeed();
    }
}
