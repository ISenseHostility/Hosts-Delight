package hostsdelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import hostsdelight.HostsDelight;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Lays whatever is on the plate flat on top of it, with the napkin of a regular beside it. */
public class SupperTableRenderer implements BlockEntityRenderer<SupperTableBlockEntity> {
    private static final ResourceLocation NAPKIN = HostsDelight.id("textures/entity/napkin.png");

    private final ItemRenderer items;

    public SupperTableRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(SupperTableBlockEntity table, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        ItemStack dish = table.getDish();
        if (table.getLevel() == null || dish.isEmpty() && table.getNapkin() == null) {
            return;
        }
        int above = LevelRenderer.getLightColor(table.getLevel(), table.getBlockPos().above());
        poses.pushPose();
        poses.translate(0.5, 1.0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180.0F - sideOfDiner(table).toYRot()));
        if (table.getNapkin() != null) {
            renderNapkin(table.getNapkin().getTextureDiffuseColors(), poses.last(), buffers.getBuffer(RenderType.entitySolid(NAPKIN)), above);
        }
        if (!dish.isEmpty()) {
            poses.translate(0.0, 0.05, 0.0);
            poses.mulPose(Axis.XP.rotationDegrees(90.0F));
            poses.scale(0.5F, 0.5F, 0.5F);
            items.renderStatic(dish, ItemDisplayContext.FIXED, above, OverlayTexture.NO_OVERLAY, poses, buffers, table.getLevel(), (int) table.getBlockPos().asLong());
        }
        poses.popPose();
    }

    /** A folded napkin, on the diner's left. */
    private static void renderNapkin(float[] color, PoseStack.Pose pose, VertexConsumer buffer, int light) {
        float x0 = 4.75F / 16, x1 = 7.25F / 16, z0 = -3.5F / 16, z1 = 3.5F / 16, y = 0.75F / 16;
        quad(pose, buffer, color, light, 0, 1, 0, new float[][]{{x0, y, z0, 0, 0}, {x0, y, z1, 0, 1}, {x1, y, z1, 1, 1}, {x1, y, z0, 1, 0}});
        quad(pose, buffer, color, light, 0, 0, -1, new float[][]{{x1, 0, z0, 0, 0.1F}, {x0, 0, z0, 1, 0.1F}, {x0, y, z0, 1, 0}, {x1, y, z0, 0, 0}});
        quad(pose, buffer, color, light, 0, 0, 1, new float[][]{{x0, 0, z1, 0, 1}, {x1, 0, z1, 1, 1}, {x1, y, z1, 1, 0.9F}, {x0, y, z1, 0, 0.9F}});
        quad(pose, buffer, color, light, -1, 0, 0, new float[][]{{x0, 0, z0, 0, 0}, {x0, 0, z1, 0, 1}, {x0, y, z1, 0.1F, 1}, {x0, y, z0, 0.1F, 0}});
        quad(pose, buffer, color, light, 1, 0, 0, new float[][]{{x1, 0, z1, 1, 1}, {x1, 0, z0, 1, 0}, {x1, y, z0, 0.9F, 0}, {x1, y, z1, 0.9F, 1}});
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float[] color, int light, float nx, float ny, float nz, float[][] corners) {
        for (float[] corner : corners) {
            buffer.vertex(pose.pose(), corner[0], corner[1], corner[2]).color(color[0], color[1], color[2], 1.0F).uv(corner[3], corner[4])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        }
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
