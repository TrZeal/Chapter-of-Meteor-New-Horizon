package dev.simcreative;

import appeng.api.orientation.BlockOrientation;
import appeng.client.render.model.DriveBakedModel;
import appeng.client.render.tesr.CellLedRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import org.joml.Vector3f;

/**
 * AE2's DriveLedBlockEntityRenderer uses the exact same math and LED renderer,
 * but AE2 registers it only for its own DriveBlockEntity. Our drive block uses
 * a plain horizontal FACING property, so the base orientation is derived from
 * that value instead of AE2's IOrientableBlock strategy.
 */
public final class AuthorityDriveRenderer implements BlockEntityRenderer<AuthorityDriveBlockEntity> {
    public AuthorityDriveRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(AuthorityDriveBlockEntity drive, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (drive.getCellCount() != 10) {
            throw new IllegalStateException("Expected authority drive to have 10 slots");
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        BlockOrientation orientation = BlockOrientation.get(
                drive.getBlockState().getValue(AuthorityDriveBlock.FACING), 0);
        pose.mulPose(orientation.getQuaternion());
        pose.translate(-0.5, -0.5, -0.5);

        VertexConsumer consumer = buffers.getBuffer(CellLedRenderer.RENDER_LAYER);
        Vector3f origin = new Vector3f();
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 2; column++) {
                pose.pushPose();
                DriveBakedModel.getSlotOrigin(row, column, origin);
                pose.translate(origin.x(), origin.y(), origin.z());
                int slot = row * 2 + column;
                CellLedRenderer.renderLed(drive, slot, consumer, pose, partialTick);
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
