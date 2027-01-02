package hostsdelight.gametest;

import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import vectorwing.farmersdelight.common.crafting.CookingPotRecipe;

/** Pipes and machines of other mods ask the loader for the inventory of a block. */
public class PipeTests {
    /** The bowl or bottle that a dish from the Cooking Pot needs, which the two versions of Farmer's Delight call by another name. */
    static ItemStack servedIn(CookingPotRecipe recipe) {
        return recipe.getOutputContainer();
    }

    private static final BlockPos TABLE = new BlockPos(10, 2, 10);

    @GameTest(template = "hostsdelight:arena", batch = "platform")
    public static void pipesServeDishesAndTakeGifts(GameTestHelper helper) {
        helper.setBlock(TABLE, ModBlocks.SUPPER_TABLE.get());
        SupperTableBlockEntity table = helper.getBlockEntity(TABLE, SupperTableBlockEntity.class);
        for (Direction side : Direction.values()) {
            ResourceHandler<ItemResource> plate = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(TABLE), side);
            table.takeDish();
            helper.assertFalse(plate == null, "no inventory on side " + side);
            helper.assertValueEqual(insert(plate, Items.STONE, 1), 0, "stones that are served");
            helper.assertValueEqual(insert(plate, Items.APPLE, 3), 1, "apples that are served");
            helper.assertTrue(table.getDish().is(Items.APPLE) && table.getDish().getCount() == 1, "one apple should be on the plate");
            helper.assertValueEqual(extract(plate, Items.APPLE, 64, true), 0, "dishes that are taken");
            table.leaveGift(new ItemStack(Items.CARROT, 5));
            helper.assertValueEqual(extract(plate, Items.CARROT, 64, false), 5, "carrots that could be taken");
            helper.assertValueEqual(extract(plate, Items.CARROT, 3, true), 3, "carrots that are taken first");
            helper.assertValueEqual(extract(plate, Items.CARROT, 64, true), 2, "carrots that are taken last");
            helper.assertTrue(table.getDish().isEmpty(), "the plate should be empty now");
        }
        helper.succeed();
    }

    private static int insert(ResourceHandler<ItemResource> plate, Item item, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = plate.insert(ItemResource.of(item), amount, transaction);
            transaction.commit();
            return inserted;
        }
    }

    private static int extract(ResourceHandler<ItemResource> plate, Item item, int amount, boolean forReal) {
        try (Transaction transaction = Transaction.openRoot()) {
            int extracted = plate.extract(ItemResource.of(item), amount, transaction);
            if (forReal) {
                transaction.commit();
            }
            return extracted;
        }
    }
}
