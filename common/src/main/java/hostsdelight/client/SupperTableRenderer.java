package hostsdelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import hostsdelight.HostsDelight;
import hostsdelight.block.DiningChairBlock;
import hostsdelight.block.SupperTableBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Lays whatever is on the plate flat on top of it, with the napkin of a regular beside it. */
public class SupperTableRenderer implements BlockEntityRenderer<SupperTableBlockEntity, SupperTableRenderer.State> {
    private static final RenderType NAPKIN = RenderTypes.entitySolid(HostsDelight.id("textures/entity/napkin.png"));

    private final ItemModelResolver items;

    public static class State extends BlockEntityRenderState {
        private final ItemStackRenderState dish = new ItemStackRenderState();
        @Nullable
        private DyeColor napkin;
        private float turn;
        private int light;
    }

    public SupperTableRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SupperTableBlockEntity table, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay cracks) {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTick, camera, cracks);
        BlockPos above = table.getBlockPos().above();
        state.napkin = table.getNapkin();
        state.turn = 180.0F - sideOfDiner(table).toYRot();
        state.light = LightCoordsUtil.pack(table.getLevel().getBrightness(LightLayer.BLOCK, above), table.getLevel().getBrightness(LightLayer.SKY, above));
        items.updateForTopItem(state.dish, table.getDish(), ItemDisplayContext.FIXED, table.getLevel(), null, (int) table.getBlockPos().asLong());
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (state.dish.isEmpty() && state.napkin == null) {
            return;
        }
        int light = state.light;
        poses.pushPose();
        poses.translate(0.5F, 1.0F, 0.5F);
        poses.mulPose(new Matrix4f().rotationY(state.turn * Mth.DEG_TO_RAD));
        if (state.napkin != null) {
            int color = Napkins.color(state.napkin);
            nodes.submitCustomGeometry(poses, NAPKIN, (pose, buffer) -> renderNapkin(color, pose, buffer, light));
        }
        if (!state.dish.isEmpty()) {
            poses.translate(0.0F, 0.05F, 0.0F);
            poses.mulPose(new Matrix4f().rotationX(Mth.HALF_PI));
            poses.scale(0.5F, 0.5F, 0.5F);
            state.dish.submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, 0);
        }
        poses.popPose();
    }

    /** A folded napkin, on the diner's left. */
    private static void renderNapkin(int color, PoseStack.Pose pose, VertexConsumer buffer, int light) {
        float x0 = 4.75F / 16, x1 = 7.25F / 16, z0 = -3.5F / 16, z1 = 3.5F / 16, y = 0.75F / 16;
        quad(pose, buffer, color, light, 0, 1, 0, new float[][]{{x0, y, z0, 0, 0}, {x0, y, z1, 0, 1}, {x1, y, z1, 1, 1}, {x1, y, z0, 1, 0}});
        quad(pose, buffer, color, light, 0, 0, -1, new float[][]{{x1, 0, z0, 0, 0.1F}, {x0, 0, z0, 1, 0.1F}, {x0, y, z0, 1, 0}, {x1, y, z0, 0, 0}});
        quad(pose, buffer, color, light, 0, 0, 1, new float[][]{{x0, 0, z1, 0, 1}, {x1, 0, z1, 1, 1}, {x1, y, z1, 1, 0.9F}, {x0, y, z1, 0, 0.9F}});
        quad(pose, buffer, color, light, -1, 0, 0, new float[][]{{x0, 0, z0, 0, 0}, {x0, 0, z1, 0, 1}, {x0, y, z1, 0.1F, 1}, {x0, y, z0, 0.1F, 0}});
        quad(pose, buffer, color, light, 1, 0, 0, new float[][]{{x1, 0, z1, 1, 1}, {x1, 0, z0, 1, 0}, {x1, y, z0, 0.9F, 0}, {x1, y, z1, 0.9F, 1}});
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, int light, float nx, float ny, float nz, float[][] corners) {
        for (float[] corner : corners) {
            buffer.addVertex(pose, corner[0], corner[1], corner[2]).setColor(color).setUv(corner[3], corner[4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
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
