package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.block.JarredMobBlockEntity;
import com.cmnh.curvymagic.block.TallJarredMobBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Custom item renderer (BEWLR) for {@code curvy_magic:jarred_bookwyrm} (1-block jar) and
 * {@code curvy_magic:jarred_spirit} (2-block tall grand vessel) so inventory, hotbar, hand,
 * and JEI icons display the genuine Ars Nouveau Bookwyrm and Occultism Spirit models inside.
 */
public final class JarredMobItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static JarredMobItemRenderer instance;

    private JarredMobItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static JarredMobItemRenderer getInstance() {
        if (instance == null) {
            instance = new JarredMobItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        BlockRenderDispatcher brd = mc.getBlockRenderer();
        Level level = mc.level;
        boolean isSpirit = stack.is(CurvyMagicMod.JARRED_SPIRIT_ITEM.get());
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(true);

        poseStack.pushPose();
        try {
            if (isSpirit) {
                // Scale the 2-block tall vessel down slightly so the full height sits cleanly in GUI/hand slots
                poseStack.translate(0.5, 0.0, 0.5);
                poseStack.scale(0.56F, 0.56F, 0.56F);
                poseStack.translate(-0.5, -0.04, -0.5);

                BlockState lower = CurvyMagicMod.JARRED_SPIRIT_BLOCK.get().defaultBlockState()
                    .setValue(TallJarredMobBlock.HALF, DoubleBlockHalf.LOWER);
                BlockState upper = CurvyMagicMod.JARRED_SPIRIT_BLOCK.get().defaultBlockState()
                    .setValue(TallJarredMobBlock.HALF, DoubleBlockHalf.UPPER);
                renderCutoutBlock(brd, lower, poseStack, bufferSource, packedLight, packedOverlay);
                poseStack.pushPose();
                poseStack.translate(0.0, 1.0, 0.0);
                renderCutoutBlock(brd, upper, poseStack, bufferSource, packedLight, packedOverlay);
                poseStack.popPose();

                if (level != null) {
                    String spiritId = JarredMobBlockEntity.readSpiritId(stack);
                    JarredMobRenderer.renderJarredEntity(
                        level, spiritId, true, 0.0, 180.0F, partialTick, poseStack, bufferSource, packedLight
                    );
                }
            } else {
                BlockState jarState = CurvyMagicMod.JARRED_BOOKWYRM_BLOCK.get().defaultBlockState();
                renderCutoutBlock(brd, jarState, poseStack, bufferSource, packedLight, packedOverlay);

                if (level != null) {
                    JarredMobRenderer.renderJarredEntity(
                        level, JarredMobBlockEntity.DEFAULT_BOOKWYRM, false, 0.0, 180.0F,
                        partialTick, poseStack, bufferSource, packedLight
                    );
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderCutoutBlock(BlockRenderDispatcher brd, BlockState state,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int packedLight, int packedOverlay) {
        BakedModel model = brd.getBlockModel(state);
        VertexConsumer vc = bufferSource.getBuffer(Sheets.cutoutBlockSheet());
        brd.getModelRenderer().renderModel(
            poseStack.last(), vc, state, model,
            1.0F, 1.0F, 1.0F, packedLight, packedOverlay, ModelData.EMPTY, RenderType.cutout()
        );
    }
}
