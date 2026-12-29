package dev.simcreative.domain;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.simcreative.SimCreativeMod;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 3D BlockEntityRenderer for the refined Genshin-style White Quartz & Champagne-Gold Astral Domain Gate:
 * - Authentic Minecraft 16px/block world-space UV tiling on seamless alabaster marble & brushed gold.
 * - Graceful proportions (~3.4w x 4.6h): two-step chamfered plinth, fluted twin columns with integrated
 *   stepped temple buttresses, curved 9-segment stone-and-gold archway, and a delicate celestial halo crest.
 * - Sculpted 3D twin doors (left + mirrored right forming a unified circular celestial medallion)
 *   that implode toward center upon tier-key activation into a tier-colored curtain & 3D Boss hologram.
 */
public final class DomainGateRenderer implements BlockEntityRenderer<DomainGateBlockEntity> {
    private static final ResourceLocation MARBLE_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_marble.png");
    private static final ResourceLocation GOLD_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_gold.png");
    private static final ResourceLocation DOOR_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_door.png");
    private static final ResourceLocation CURTAIN_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/misc/domain_curtain.png");

    // Five distinct soft-luminous tier energy curtain colors (R, G, B in 0..255)
    private static final int[][] TIER_RGB = {
            {110, 205, 255},  // I   - Starshard Sky Blue
            {94, 238, 194},   // II  - Mithril Mint Cyan
            {148, 245, 128},  // III - Quantum Emerald
            {202, 140, 255},  // IV  - Astral Violet
            {255, 184, 96}    // V   - Infinity Solar Gold
    };

    private static final Map<String, Entity> HOLOGRAM_CACHE = new HashMap<>();
    private static Level cachedLevel = null;

    public DomainGateRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public AABB getRenderBoundingBox(DomainGateBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.8, 7.5, 2.8);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void render(DomainGateBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) return;

        Direction facing = Direction.NORTH;
        if (be.getBlockState().hasProperty(DomainBlocks.DomainGateBlock.FACING)) {
            facing = be.getBlockState().getValue(DomainBlocks.DomainGateBlock.FACING);
        }

        double timeSec = Util.getMillis() * 0.001;
        int tierIdx = Math.max(0, Math.min(4, be.tier() - 1));
        int[] rgb = TIER_RGB[tierIdx];
        int state = be.gateState();

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(facingToYaw(facing)));

        // 1. White alabaster-quartz temple archway (world-scaled 16px/block UVs, zero stretched textures)
        VertexConsumer marbleVc = buffers.getBuffer(RenderType.entityCutoutNoCull(MARBLE_TEX));
        renderMarbleFrame(pose, marbleVc, packedLight);

        // 2. Restrained brushed champagne-gold trims, collars, arch inner rib & keystone accent
        VertexConsumer goldVc = buffers.getBuffer(RenderType.entityCutoutNoCull(GOLD_TEX));
        renderGoldAccents(pose, goldVc, packedLight);

        // 3. Delicate celestial halo ring & slender 4-point star crystal above the arch keystone
        renderCelestialCrest(pose, goldVc, buffers, packedLight, timeSec, state, rgb);

        // 4. Sculpted twin doors / implosion collapse animation / tier-colored energy curtain
        // Each leaf is 0.96w x 2.88h (exact 1:3 aspect matching 24x72 door texture -> perfectly round seal, flush at x=0)
        float doorCenterY = 1.66F;
        if (state == DomainGateBlockEntity.STATE_IDLE || state == DomainGateBlockEntity.STATE_ARMED) {
            VertexConsumer doorVc = buffers.getBuffer(RenderType.entityCutoutNoCull(DOOR_TEX));
            renderDoorLeaf(pose, doorVc, true, -0.96F, 0.22F, -0.07F, 0.0F, 3.10F, 0.07F, packedLight);
            renderDoorLeaf(pose, doorVc, false, 0.0F, 0.22F, -0.07F, 0.96F, 3.10F, 0.07F, packedLight);

            if (state == DomainGateBlockEntity.STATE_ARMED) {
                float pulse = 0.72F + 0.28F * (float) Math.sin(timeSec * 4.5);
                renderSoftRing(pose, buffers, 0.0F, doorCenterY, 0.11F, 0.44F * pulse, 0.032F, rgb[0], rgb[1], rgb[2], 210, timeSec);
                renderSoftRing(pose, buffers, 0.0F, doorCenterY, -0.11F, 0.44F * pulse, 0.032F, rgb[0], rgb[1], rgb[2], 210, -timeSec);
            }
        } else if (state == DomainGateBlockEntity.STATE_COLLAPSING) {
            float progress = Mth.clamp((be.animTicks() + partialTick) / (float) DomainGateBlockEntity.COLLAPSE_DURATION_TICKS, 0.0F, 1.0F);
            if (progress < 0.65F) {
                float c = progress / 0.65F;
                float ease = c * c * c;
                float scale = Math.max(0.03F, 1.0F - ease * 0.97F);
                float tiltDeg = ease * 22.0F;
                float jitter = (c > 0.5F) ? (float) Math.sin(timeSec * 65.0) * 0.02F * c : 0.0F;

                VertexConsumer doorVc = buffers.getBuffer(RenderType.entityCutoutNoCull(DOOR_TEX));
                pose.pushPose();
                pose.translate(jitter, doorCenterY, 0.0);
                pose.scale(scale, scale, scale);
                pose.mulPose(Axis.YP.rotationDegrees(tiltDeg));
                renderDoorLeaf(pose, doorVc, true, -0.96F, -1.44F, -0.07F, 0.0F, 1.44F, 0.07F, LightTexture.FULL_BRIGHT);
                pose.popPose();

                pose.pushPose();
                pose.translate(-jitter, doorCenterY, 0.0);
                pose.scale(scale, scale, scale);
                pose.mulPose(Axis.YP.rotationDegrees(-tiltDeg));
                renderDoorLeaf(pose, doorVc, false, 0.0F, -1.44F, -0.07F, 0.96F, 1.44F, 0.07F, LightTexture.FULL_BRIGHT);
                pose.popPose();

                float ringR = Mth.lerp(ease, 1.32F, 0.10F);
                renderSoftRing(pose, buffers, 0.0F, doorCenterY, 0.12F, ringR, 0.045F, rgb[0], rgb[1], rgb[2], 235, timeSec * 3.0);
                renderSoftRing(pose, buffers, 0.0F, doorCenterY, -0.12F, ringR, 0.045F, rgb[0], rgb[1], rgb[2], 235, -timeSec * 3.0);
            } else {
                // Phase B: Singularity expands radially outward into the tier-colored energy curtain
                float e = (progress - 0.65F) / 0.35F;
                float openScale = 1.0F - (1.0F - e) * (1.0F - e) * (1.0F - e);
                renderEnergyCurtain(pose, buffers, openScale, openScale, rgb, timeSec);
            }
        } else if (state == DomainGateBlockEntity.STATE_OPEN) {
            renderEnergyCurtain(pose, buffers, 1.0F, 1.0F, rgb, timeSec);

            if (be.isBossDomain() && !be.bossEntityId().isEmpty()) {
                renderBossHologram(be, level, pose, buffers, partialTick, timeSec, rgb);
            } else {
                renderArtifactEmblem(be, pose, buffers, timeSec, rgb);
            }

            renderStatusLabel(be, pose, buffers);
        }

        pose.popPose();
    }

    /** Clean, noble white quartz-marble temple structure with true world-space UV tiling. */
    private void renderMarbleFrame(PoseStack pose, VertexConsumer vc, int light) {
        // Two-step smooth chamfered plinth base
        drawTiledBox(pose, vc, -1.68F, 0.00F, -0.52F, 1.68F, 0.12F, 0.52F, 248, 246, 242, 255, light);
        drawTiledBox(pose, vc, -1.46F, 0.12F, -0.40F, 1.46F, 0.22F, 0.40F, 255, 254, 250, 255, light);

        // Twin fluted columns + integrated stepped temple buttresses (left & right)
        for (int side : new int[]{-1, 1}) {
            float cx = side * 1.14F;
            // Column pedestal base
            drawTiledBox(pose, vc, cx - 0.27F, 0.22F, -0.28F, cx + 0.27F, 0.52F, 0.28F, 250, 248, 244, 255, light);
            drawTiledBox(pose, vc, cx - 0.23F, 0.52F, -0.24F, cx + 0.23F, 0.62F, 0.24F, 242, 240, 236, 255, light);

            // Main column core shaft
            drawTiledBox(pose, vc, cx - 0.18F, 0.62F, -0.19F, cx + 0.18F, 2.94F, 0.19F, 255, 255, 255, 255, light);
            // Subtle 3D raised vertical corner ribs (creates authentic fluted column depth)
            for (int rx : new int[]{-1, 1}) {
                for (int rz : new int[]{-1, 1}) {
                    float fx = cx + rx * 0.165F;
                    float fz = rz * 0.175F;
                    drawTiledBox(pose, vc, fx - 0.035F, 0.66F, fz - 0.035F, fx + 0.035F, 2.90F, fz + 0.035F,
                            246, 244, 240, 255, light);
                }
            }

            // Stepped Ionic/temple capital
            drawTiledBox(pose, vc, cx - 0.23F, 2.94F, -0.24F, cx + 0.23F, 3.04F, 0.24F, 246, 244, 240, 255, light);
            drawTiledBox(pose, vc, cx - 0.28F, 3.04F, -0.29F, cx + 0.28F, 3.16F, 0.29F, 255, 254, 250, 255, light);

            // Smoothly tapered stone side buttresses hugging the columns (no protruding ears)
            float outerBase = side * 1.44F;
            float outerMid  = side * 1.38F;
            float outerTop  = side * 1.32F;
            drawTiledBox(pose, vc, Math.min(cx, outerBase), 0.22F, -0.20F, Math.max(cx, outerBase), 0.94F, 0.20F,
                    244, 242, 238, 255, light);
            drawTiledBox(pose, vc, Math.min(cx, outerMid), 0.94F, -0.16F, Math.max(cx, outerMid), 1.92F, 0.16F,
                    248, 246, 242, 255, light);
            drawTiledBox(pose, vc, Math.min(cx, outerTop), 1.92F, -0.13F, Math.max(cx, outerTop), 2.94F, 0.13F,
                    252, 250, 246, 255, light);

            // Inner recessed doorway jamb lining
            float jx = side * 0.98F;
            drawTiledBox(pose, vc, jx - 0.03F, 0.22F, -0.14F, jx + 0.03F, 3.12F, 0.14F, 232, 229, 224, 255, light);
        }

        // Clean horizontal entablature beam above columns
        drawTiledBox(pose, vc, -1.46F, 3.12F, -0.26F, 1.46F, 3.28F, 0.26F, 252, 250, 246, 255, light);

        // Smooth mitered 16-segment semicircular white-marble arch (zero box overlap, zero Z-fighting)
        float archBaseY = 3.24F;
        float ryScale = 0.66F;
        drawMiteredArch(pose, vc, archBaseY, 0.88F, 1.18F, ryScale, -0.22F, 0.22F, 16, 252, 250, 246, 255, light);

        // Solid recessed semicircular marble tympanum filling the arch cleanly (eliminates hollow handle look)
        drawMiteredArch(pose, vc, archBaseY, 0.0F, 0.83F, ryScale, -0.11F, 0.11F, 16, 238, 235, 230, 255, light);

        // Central carved marble keystone perched cleanly at the arch apex
        float apexY = archBaseY + 1.18F * ryScale; // 4.02
        drawTiledBox(pose, vc, -0.15F, apexY - 0.22F, -0.25F, 0.15F, apexY + 0.06F, 0.25F, 255, 255, 255, 255, light);
        drawTiledBox(pose, vc, -0.20F, apexY + 0.02F, -0.22F, 0.20F, apexY + 0.10F, 0.22F, 250, 248, 244, 255, light);
    }

    /** Restrained, soft champagne-gold moldings that accentuate rather than overwhelm the marble. */
    private void renderGoldAccents(PoseStack pose, VertexConsumer vc, int light) {
        // Subtle threshold inlay line on top plinth step
        drawTiledBox(pose, vc, -1.00F, 0.205F, -0.15F, 1.00F, 0.23F, 0.15F, 248, 242, 226, 255, light);

        // Column base & capital gold collar rings
        for (int side : new int[]{-1, 1}) {
            float cx = side * 1.14F;
            drawTiledBox(pose, vc, cx - 0.245F, 0.56F, -0.255F, cx + 0.245F, 0.62F, 0.255F, 255, 250, 236, 255, light);
            drawTiledBox(pose, vc, cx - 0.245F, 2.91F, -0.255F, cx + 0.245F, 2.97F, 0.255F, 255, 250, 236, 255, light);
        }

        // Thin gilded frieze strip under entablature
        drawTiledBox(pose, vc, -1.48F, 3.09F, -0.275F, 1.48F, 3.14F, 0.275F, 255, 250, 236, 255, light);

        // Seamless mitered inner golden arch molding framing the recessed marble tympanum
        float archBaseY = 3.24F;
        float ryScale = 0.66F;
        drawMiteredArch(pose, vc, archBaseY, 0.80F, 0.89F, ryScale, -0.17F, 0.17F, 16, 255, 250, 236, 255, light);

        // Subtle sculpted golden star emblem mounted on both front & back of the recessed tympanum
        float emblemY = archBaseY + 0.28F;
        for (float zSide : new float[]{-0.125F, 0.125F}) {
            drawTiledBox(pose, vc, -0.045F, emblemY - 0.19F, zSide - 0.015F, 0.045F, emblemY + 0.19F, zSide + 0.015F,
                    255, 250, 236, 255, light);
            drawTiledBox(pose, vc, -0.19F, emblemY - 0.045F, zSide - 0.015F, 0.19F, emblemY + 0.045F, zSide + 0.015F,
                    255, 250, 236, 255, light);
            pose.pushPose();
            pose.translate(0.0F, emblemY, zSide);
            pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
            drawTiledBox(pose, vc, -0.095F, -0.095F, -0.02F, 0.095F, 0.095F, 0.02F, 255, 252, 240, 255, light);
            pose.popPose();
        }
    }

    /** Delicate Genshin-inspired celestial halo ring & slender 4-point star gem above the arch keystone. */
    private void renderCelestialCrest(PoseStack pose, VertexConsumer goldVc, MultiBufferSource buffers,
                                      int light, double timeSec, int state, int[] rgb) {
        boolean active = (state != DomainGateBlockEntity.STATE_IDLE);
        float bob = (float) Math.sin(timeSec * 2.2) * 0.03F;
        float cy = 4.40F + bob;

        // Smooth mitered full circular golden halo ring (zero overlap)
        pose.pushPose();
        pose.translate(0.0F, cy, 0.0F);
        drawMiteredCircleRing(pose, goldVc, 0.20F, 0.245F, -0.022F, 0.022F, 16,
                255, 250, 236, 255, active ? LightTexture.FULL_BRIGHT : light);

        // Slender rotating 4-point star diamond inside the halo
        int sr = active ? (255 + rgb[0]) / 2 : 250;
        int sg = active ? (238 + rgb[1]) / 2 : 232;
        int sb = active ? (185 + rgb[2]) / 2 : 178;
        VertexConsumer glowVc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        pose.mulPose(Axis.YP.rotationDegrees((float) (timeSec * (active ? 60.0 : 18.0))));
        drawTiledBox(pose, glowVc, -0.038F, -0.155F, -0.02F, 0.038F, 0.155F, 0.02F, sr, sg, sb, 235, LightTexture.FULL_BRIGHT);
        drawTiledBox(pose, glowVc, -0.135F, -0.038F, -0.02F, 0.135F, 0.038F, 0.02F, sr, sg, sb, 235, LightTexture.FULL_BRIGHT);
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        drawTiledBox(pose, glowVc, -0.06F, -0.06F, -0.028F, 0.06F, 0.06F, 0.028F, 255, 252, 240, 245, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** Renders a sculpted door leaf using the 32x64 door texture (right leaf mirrors U for seamless central seal). */
    private void renderDoorLeaf(PoseStack pose, VertexConsumer vc, boolean leftLeaf,
                                float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float u0 = leftLeaf ? 0.0F : 1.0F;
        float u1 = leftLeaf ? 1.0F : 0.0F;
        // +Z front face (full door artwork, mirrored on right leaf)
        vtx(vc, m, p, x0, y0, z1, u0, 1.0F, 0, 0, 1, 255, 255, 255, 255, light);
        vtx(vc, m, p, x1, y0, z1, u1, 1.0F, 0, 0, 1, 255, 255, 255, 255, light);
        vtx(vc, m, p, x1, y1, z1, u1, 0.0F, 0, 0, 1, 255, 255, 255, 255, light);
        vtx(vc, m, p, x0, y1, z1, u0, 0.0F, 0, 0, 1, 255, 255, 255, 255, light);
        // -Z back face (mirrored so the circular seal also aligns cleanly from behind!)
        vtx(vc, m, p, x1, y0, z0, u1, 1.0F, 0, 0, -1, 248, 246, 242, 255, light);
        vtx(vc, m, p, x0, y0, z0, u0, 1.0F, 0, 0, -1, 248, 246, 242, 255, light);
        vtx(vc, m, p, x0, y1, z0, u0, 0.0F, 0, 0, -1, 248, 246, 242, 255, light);
        vtx(vc, m, p, x1, y1, z0, u1, 0.0F, 0, 0, -1, 248, 246, 242, 255, light);
        // Thin stone side/top/bottom edges sampled from the clean outer marble strip (u = 0.0..0.06)
        float eu0 = 0.0F, eu1 = 0.06F;
        // -X
        vtx(vc, m, p, x0, y0, z0, eu0, 1.0F, -1, 0, 0, 236, 234, 230, 255, light);
        vtx(vc, m, p, x0, y0, z1, eu1, 1.0F, -1, 0, 0, 236, 234, 230, 255, light);
        vtx(vc, m, p, x0, y1, z1, eu1, 0.0F, -1, 0, 0, 236, 234, 230, 255, light);
        vtx(vc, m, p, x0, y1, z0, eu0, 0.0F, -1, 0, 0, 236, 234, 230, 255, light);
        // +X
        vtx(vc, m, p, x1, y0, z1, eu0, 1.0F, 1, 0, 0, 236, 234, 230, 255, light);
        vtx(vc, m, p, x1, y0, z0, eu1, 1.0F, 1, 0, 0, 236, 234, 230, 255, light);
        vtx(vc, m, p, x1, y1, z0, eu1, 0.0F, 1, 0, 0, 236, 234, 230, 255, light);
        vtx(vc, m, p, x1, y1, z1, eu0, 0.0F, 1, 0, 0, 236, 234, 230, 255, light);
        // +Y
        vtx(vc, m, p, x0, y1, z1, eu0, 0.06F, 0, 1, 0, 246, 244, 240, 255, light);
        vtx(vc, m, p, x1, y1, z1, eu1, 0.06F, 0, 1, 0, 246, 244, 240, 255, light);
        vtx(vc, m, p, x1, y1, z0, eu1, 0.0F, 0, 1, 0, 246, 244, 240, 255, light);
        vtx(vc, m, p, x0, y1, z0, eu0, 0.0F, 0, 1, 0, 246, 244, 240, 255, light);
        // -Y
        vtx(vc, m, p, x0, y0, z0, eu0, 0.06F, 0, -1, 0, 224, 220, 214, 255, light);
        vtx(vc, m, p, x1, y0, z0, eu1, 0.06F, 0, -1, 0, 224, 220, 214, 255, light);
        vtx(vc, m, p, x1, y0, z1, eu1, 0.0F, 0, -1, 0, 224, 220, 214, 255, light);
        vtx(vc, m, p, x0, y0, z1, eu0, 0.0F, 0, -1, 0, 224, 220, 214, 255, light);
    }

    private void renderEnergyCurtain(PoseStack pose, MultiBufferSource buffers,
                                     float scaleX, float scaleY, int[] rgb, double timeSec) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        float cx = 0.0F;
        float cy = 1.66F;
        float hw = 0.95F * Mth.clamp(scaleX, 0.02F, 1.0F);
        float hh = 1.44F * Mth.clamp(scaleY, 0.02F, 1.0F);
        float scroll = (float) ((timeSec * 0.14) % 1.0);
        float pulse = 0.86F + 0.14F * (float) Math.sin(timeSec * 3.2);
        int alpha = (int) (175 * pulse);

        drawCurtainQuad(pose, vc, cx - hw, cy - hh, cx + hw, cy + hh, 0.035F, scroll, rgb[0], rgb[1], rgb[2], alpha);
        drawCurtainQuad(pose, vc, cx - hw, cy - hh, cx + hw, cy + hh, -0.035F, -scroll, rgb[0], rgb[1], rgb[2], alpha);

        int coreR = Math.min(255, rgb[0] + 55);
        int coreG = Math.min(255, rgb[1] + 55);
        int coreB = Math.min(255, rgb[2] + 55);
        drawCurtainQuad(pose, vc, cx - hw * 0.90F, cy - hh * 0.92F, cx + hw * 0.90F, cy + hh * 0.92F,
                0.0F, scroll * 1.3F, coreR, coreG, coreB, 105);
    }

    private void renderBossHologram(DomainGateBlockEntity be, Level level, PoseStack pose,
                                    MultiBufferSource buffers, float partialTick, double timeSec, int[] rgb) {
        Entity hologram = getOrCreateHologram(level, be.bossEntityId());
        if (hologram == null) {
            renderArtifactEmblem(be, pose, buffers, timeSec, rgb);
            return;
        }

        float w = Math.max(0.6F, hologram.getBbWidth());
        float h = Math.max(0.8F, hologram.getBbHeight());
        float fit = Mth.clamp(Math.min(1.45F / w, 1.72F / h), 0.16F, 1.0F);
        float bob = (float) Math.sin(timeSec * 2.2) * 0.07F;

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        pose.pushPose();
        pose.translate(0.0, 4.82 + bob, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees((float) (timeSec * 30.0)));
        pose.scale(fit, fit, fit);

        float tr = (rgb[0] / 255.0F) * 0.72F + 0.28F;
        float tg = (rgb[1] / 255.0F) * 0.72F + 0.28F;
        float tb = (rgb[2] / 255.0F) * 0.72F + 0.28F;
        RenderSystem.setShaderColor(tr, tg, tb, 0.70F);
        try {
            hologram.tickCount = (int) (timeSec * 20.0);
            dispatcher.setRenderShadow(false);
            dispatcher.render(hologram, 0.0, 0.0, 0.0, 0.0F, partialTick, pose, buffers, LightTexture.FULL_BRIGHT);
        } catch (Throwable ignored) {
            renderArtifactEmblem(be, pose, buffers, timeSec, rgb);
        } finally {
            dispatcher.setRenderShadow(true);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        pose.popPose();
    }

    private void renderArtifactEmblem(DomainGateBlockEntity be, PoseStack pose,
                                      MultiBufferSource buffers, double timeSec, int[] rgb) {
        ItemStack stack = resolvePreviewItem(be.previewItemId());
        float bob = (float) Math.sin(timeSec * 2.4) * 0.08F;
        pose.pushPose();
        pose.translate(0.0, 5.20 + bob, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees((float) (timeSec * 42.0)));
        pose.scale(1.22F, 1.22F, 1.22F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, buffers, be.getLevel(), 0);
        pose.popPose();

        renderSoftRing(pose, buffers, 0.0F, 5.20F + bob, 0.0F, 0.54F, 0.03F, rgb[0], rgb[1], rgb[2], 175, timeSec);
    }

    private void renderStatusLabel(DomainGateBlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Component line = be.expectedCount() > 1
                ? Component.translatable("gui.simcreative.domain.gate_party_progress", be.enteredCount(), be.expectedCount())
                : Component.translatable("gui.simcreative.domain.gate_step_in", be.domainName());
        double labelY = (be.isBossDomain() && !be.bossEntityId().isEmpty()) ? 6.82 : 6.08;

        pose.pushPose();
        pose.translate(0.0, labelY, 0.0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-0.024F, -0.024F, 0.024F);
        Matrix4f mat = pose.last().pose();
        float x = -font.width(line) / 2.0F;
        font.drawInBatch(line, x, 0.0F, 0xFFF5D57A, false, mat, buffers,
                Font.DisplayMode.NORMAL, 0x9912101E, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** Smooth 16-segment circular luminous ring (replaces boxy square ring). */
    private void renderSoftRing(PoseStack pose, MultiBufferSource buffers,
                                float cx, float cy, float cz, float radius, float halfThick,
                                int r, int g, int b, int a, double rotSec) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        pose.pushPose();
        pose.translate(cx, cy, cz);
        pose.mulPose(Axis.ZP.rotationDegrees((float) (rotSec * 55.0)));
        int segs = 16;
        float segHalfLen = (float) (Math.PI * radius / segs) * 1.05F;
        for (int i = 0; i < segs; i++) {
            float ang = (float) (2.0 * Math.PI * i / segs);
            float sx = (float) Math.cos(ang) * radius;
            float sy = (float) Math.sin(ang) * radius;
            pose.pushPose();
            pose.translate(sx, sy, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.toDegrees(ang) + 90.0F));
            drawCurtainQuad(pose, vc, -segHalfLen, -halfThick, segHalfLen, halfThick, 0.0F, 0.0F, r, g, b, a);
            pose.popPose();
        }
        pose.popPose();
    }

    private static Entity getOrCreateHologram(Level level, String entityId) {
        if (cachedLevel != level) {
            HOLOGRAM_CACHE.clear();
            cachedLevel = level;
        }
        if (HOLOGRAM_CACHE.containsKey(entityId)) {
            return HOLOGRAM_CACHE.get(entityId);
        }
        ResourceLocation loc = ResourceLocation.tryParse(entityId);
        if (loc == null) return null;
        Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(loc);
        if (opt.isEmpty()) return null;
        try {
            Entity created = opt.get().create(level);
            HOLOGRAM_CACHE.put(entityId, created);
            return created;
        } catch (Throwable ignored) {
            HOLOGRAM_CACHE.put(entityId, null);
            return null;
        }
    }

    private static ItemStack resolvePreviewItem(String id) {
        if (id != null && !id.isBlank()) {
            ResourceLocation loc = ResourceLocation.tryParse(id);
            if (loc != null) {
                Item item = BuiltInRegistries.ITEM.get(loc);
                if (item != Items.AIR) return new ItemStack(item);
            }
        }
        return new ItemStack(Items.NETHER_STAR);
    }

    private static void drawCurtainQuad(PoseStack pose, VertexConsumer vc,
                                        float x0, float y0, float x1, float y1, float z,
                                        float vOffset, int r, int g, int b, int a) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float v0 = vOffset;
        float v1 = vOffset + 1.0F;
        vtx(vc, m, p, x0, y0, z, 0, v1, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y0, z, 1, v1, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y1, z, 1, v0, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x0, y1, z, 0, v0, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x0, y1, z, 0, v0, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y1, z, 1, v0, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y0, z, 1, v1, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x0, y0, z, 0, v1, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
    }

    /**
     * Draws a smooth mitered semicircular (0..PI) extruded arch or solid tympanum (when rIn == 0),
     * with world-scaled UV coordinates and zero overlapping boxes or Z-fighting.
     */
    private static void drawMiteredArch(PoseStack pose, VertexConsumer vc,
                                        float baseY, float rIn, float rOut, float ryScale,
                                        float z0, float z1, int segments,
                                        int r, int g, int b, int a, int light) {
        drawMiteredArcSpan(pose, vc, baseY, rIn, rOut, ryScale, z0, z1, 0.0, Math.PI, segments, r, g, b, a, light);
    }

    private static void drawMiteredCircleRing(PoseStack pose, VertexConsumer vc,
                                              float rIn, float rOut, float z0, float z1, int segments,
                                              int r, int g, int b, int a, int light) {
        drawMiteredArcSpan(pose, vc, 0.0F, rIn, rOut, 1.0F, z0, z1, 0.0, Math.PI * 2.0, segments, r, g, b, a, light);
    }

    private static void drawMiteredArcSpan(PoseStack pose, VertexConsumer vc,
                                           float baseY, float rIn, float rOut, float ryScale,
                                           float z0, float z1, double startRad, double endRad, int segments,
                                           int r, int g, int b, int a, int light) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float depth = Math.max(0.01F, z1 - z0);
        for (int i = 0; i < segments; i++) {
            double a0 = startRad + (endRad - startRad) * i / segments;
            double a1 = startRad + (endRad - startRad) * (i + 1) / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float ix0 = c0 * rIn,  iy0 = baseY + s0 * rIn * ryScale;
            float ox0 = c0 * rOut, oy0 = baseY + s0 * rOut * ryScale;
            float ix1 = c1 * rIn,  iy1 = baseY + s1 * rIn * ryScale;
            float ox1 = c1 * rOut, oy1 = baseY + s1 * rOut * ryScale;

            // Front face (+Z) with planar world-space UVs
            vtx(vc, m, p, ix0, iy0, z1, ix0, -iy0, 0, 0, 1, r, g, b, a, light);
            vtx(vc, m, p, ox0, oy0, z1, ox0, -oy0, 0, 0, 1, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z1, ox1, -oy1, 0, 0, 1, r, g, b, a, light);
            vtx(vc, m, p, ix1, iy1, z1, ix1, -iy1, 0, 0, 1, r, g, b, a, light);

            // Back face (-Z)
            vtx(vc, m, p, ix1, iy1, z0, ix1, -iy1, 0, 0, -1, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z0, ox1, -oy1, 0, 0, -1, r, g, b, a, light);
            vtx(vc, m, p, ox0, oy0, z0, ox0, -oy0, 0, 0, -1, r, g, b, a, light);
            vtx(vc, m, p, ix0, iy0, z0, ix0, -iy0, 0, 0, -1, r, g, b, a, light);

            // Outer rim quad
            float nxOut = (c0 + c1) * 0.5F;
            float nyOut = (s0 + s1) * 0.5F;
            float nLen = (float) Math.hypot(nxOut, nyOut);
            if (nLen > 1e-4F) { nxOut /= nLen; nyOut /= nLen; }
            float arcLen = (float) Math.hypot(ox1 - ox0, oy1 - oy0);
            vtx(vc, m, p, ox0, oy0, z1, 0, depth, nxOut, nyOut, 0, r, g, b, a, light);
            vtx(vc, m, p, ox0, oy0, z0, 0, 0,     nxOut, nyOut, 0, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z0, arcLen, 0,     nxOut, nyOut, 0, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z1, arcLen, depth, nxOut, nyOut, 0, r, g, b, a, light);

            // Inner rim quad (when hollow ring)
            if (rIn > 0.01F) {
                float inLen = (float) Math.hypot(ix1 - ix0, iy1 - iy0);
                vtx(vc, m, p, ix1, iy1, z1, inLen, depth, -nxOut, -nyOut, 0, r, g, b, a, light);
                vtx(vc, m, p, ix1, iy1, z0, inLen, 0,     -nxOut, -nyOut, 0, r, g, b, a, light);
                vtx(vc, m, p, ix0, iy0, z0, 0, 0,         -nxOut, -nyOut, 0, r, g, b, a, light);
                vtx(vc, m, p, ix0, iy0, z1, 0, depth,     -nxOut, -nyOut, 0, r, g, b, a, light);
            }
        }
    }

    /**
     * Draws a cuboid with world-scaled UV coordinates (1.0 UV = 1.0 Minecraft block = 16 texels),
     * preventing texture stretching on pillars, arches, plinth steps, and trims.
     */
    private static void drawTiledBox(PoseStack pose, VertexConsumer vc,
                                     float x0, float y0, float z0, float x1, float y1, float z1,
                                     int r, int g, int b, int a, int light) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float w = Math.max(0.01F, x1 - x0);
        float h = Math.max(0.01F, y1 - y0);
        float d = Math.max(0.01F, z1 - z0);

        // +Z front (width x height)
        vtx(vc, m, p, x0, y0, z1, 0, h, 0, 0, 1, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z1, w, h, 0, 0, 1, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z1, w, 0, 0, 0, 1, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z1, 0, 0, 0, 0, 1, r, g, b, a, light);
        // -Z back
        vtx(vc, m, p, x1, y0, z0, 0, h, 0, 0, -1, r, g, b, a, light);
        vtx(vc, m, p, x0, y0, z0, w, h, 0, 0, -1, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z0, w, 0, 0, 0, -1, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z0, 0, 0, 0, 0, -1, r, g, b, a, light);
        // -X west (depth x height)
        vtx(vc, m, p, x0, y0, z0, 0, h, -1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y0, z1, d, h, -1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z1, d, 0, -1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z0, 0, 0, -1, 0, 0, r, g, b, a, light);
        // +X east
        vtx(vc, m, p, x1, y0, z1, 0, h, 1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z0, d, h, 1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z0, d, 0, 1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z1, 0, 0, 1, 0, 0, r, g, b, a, light);
        // +Y top (width x depth)
        vtx(vc, m, p, x0, y1, z1, 0, d, 0, 1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z1, w, d, 0, 1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z0, w, 0, 0, 1, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z0, 0, 0, 0, 1, 0, r, g, b, a, light);
        // -Y bottom
        vtx(vc, m, p, x0, y0, z0, 0, d, 0, -1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z0, w, d, 0, -1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z1, w, 0, 0, -1, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y0, z1, 0, 0, 0, -1, 0, r, g, b, a, light);
    }

    private static void vtx(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                            float x, float y, float z, float u, float v,
                            float nx, float ny, float nz,
                            int r, int g, int b, int a, int light) {
        vc.addVertex(mat, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    private static float facingToYaw(Direction facing) {
        return switch (facing) {
            case SOUTH -> 0.0F;
            case WEST -> -90.0F;
            case NORTH -> 180.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };
    }
}
