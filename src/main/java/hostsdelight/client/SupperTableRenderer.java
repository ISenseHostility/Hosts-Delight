package hostsdelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Lays whatever is on the plate flat on top of it. */
public class SupperTableRenderer implements BlockEntityRenderer<SupperTableBlockEntity> {
    private final ItemRenderer items;

    public SupperTableRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(SupperTableBlockEntity table, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        ItemStack dish = table.getDish();
        if (dish.isEmpty() || table.getLevel() == null) {
            return;
        }
        poses.pushPose();
        poses.translate(0.5, 1.05, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180.0F - sideOfDiner(table).toYRot()));
        poses.mulPose(Axis.XP.rotationDegrees(90.0F));
        poses.scale(0.5F, 0.5F, 0.5F);
        int above = LevelRenderer.getLightColor(table.getLevel(), table.getBlockPos().above());
        items.renderStatic(dish, ItemDisplayContext.FIXED, above, OverlayTexture.NO_OVERLAY, poses, buffers, table.getLevel(), (int) table.getBlockPos().asLong());
        poses.popPose();
    }

    /** Which side of the table someone eats this dish from, so it can be laid the right way up for them. */
    private static Direction sideOfDiner(SupperTableBlockEntity table) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState neighbor = table.getLevel().getBlockState(table.getBlockPos().relative(side));
            if (neighbor.getBlock() instanceof DiningChairBlock && neighbor.getValue(DiningChairBlock.FACING) == side.getOpposite()) {
                return side;
            }
        }
        return Direction.NORTH;
    }
}
