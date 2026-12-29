package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.block.JarredMobBlock;
import com.cmnh.curvymagic.block.JarredMobBlockEntity;
import com.cmnh.curvymagic.block.TallJarredMobBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Renders the genuine live-animated entity model inside placed {@code curvy_magic:jarred_bookwyrm}
 * (Ars Nouveau Bookwyrm in a 1-block jar) and {@code curvy_magic:jarred_spirit}
 * (Occultism Foliot / Djinni / Afrit / Marid in a 2-block tall grand vessel).
 */
public final class JarredMobRenderer implements BlockEntityRenderer<JarredMobBlockEntity> {
    private static final Map<String, Entity> ENTITY_CACHE = new HashMap<>();
    @Nullable
    private static Level cachedLevel;

    public JarredMobRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(JarredMobBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockState state = be.getBlockState();
        Direction facing = Direction.NORTH;
        if (state.hasProperty(TallJarredMobBlock.FACING)) {
            facing = state.getValue(TallJarredMobBlock.FACING);
        } else if (state.hasProperty(JarredMobBlock.FACING)) {
            facing = state.getValue(JarredMobBlock.FACING);
        }
        BlockPos p = be.getBlockPos();
        double phase = ((p.getX() * 31L + p.getY() * 17L + p.getZ() * 13L) & 0xFF) * 0.05;
        renderJarredEntity(
            level,
            be.getEntityId(),
            be.isSpiritJar(),
            phase,
            -facing.toYRot(),
            partialTick,
            poseStack,
            bufferSource,
            packedLight
        );
    }

    @Override
    public AABB getRenderBoundingBox(JarredMobBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        if (be.isSpiritJar()) {
            return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 2.0, pos.getZ() + 1.0);
        }
        return new AABB(pos);
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    @Nullable
    static Entity getOrCreatePreviewEntity(Level level, String entityId) {
        if (level == null || entityId == null || entityId.isBlank()) return null;
        if (cachedLevel != level) {
            ENTITY_CACHE.clear();
            cachedLevel = level;
        }
        Entity cached = ENTITY_CACHE.get(entityId);
        if (cached != null) return cached;

        ResourceLocation loc = ResourceLocation.tryParse(entityId);
        if (loc == null) return null;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(loc).orElse(null);
        if (type == null) return null;
        try {
            Entity created = type.create(level);
            if (created != null) {
                created.setNoGravity(true);
                created.setSilent(true);
                ENTITY_CACHE.put(entityId, created);
            }
            return created;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Renders the real entity model properly proportioned inside either a 1-block jar (Bookwyrm)
     * or a 2-block tall spirit vessel (Occultism Foliot / Djinni / Afrit / Marid).
     */
    static void renderJarredEntity(Level level, String entityId, boolean tallSpirit,
                                   double bobPhase, float yRotDeg, float partialTick,
                                   PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        Entity entity = getOrCreatePreviewEntity(level, entityId);
        if (entity == null) return;

        long gameTime = level.getGameTime();
        int ticks = (int) (gameTime % 1_000_000L);
        entity.tickCount = ticks;
        entity.setYRot(0.0F);
        entity.yRotO = 0.0F;
        entity.setXRot(0.0F);
        entity.xRotO = 0.0F;
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 0.0F;
            living.yBodyRotO = 0.0F;
            living.yHeadRot = 0.0F;
            living.yHeadRotO = 0.0F;
        }

        float w = Math.max(0.35F, entity.getBbWidth());
        float h = Math.max(0.35F, entity.getBbHeight());
        float scale;
        double baseY;
        double bob;
        if (tallSpirit) {
            // 2-block tall chamber (interior ~0.78 wide x 1.65 tall): keep Occultism spirits large & imposing
            scale = Math.min(0.72F / w, 1.48F / h);
            scale = Math.max(0.42F, Math.min(0.95F, scale));
            baseY = 0.14;
            bob = 0.045 * Math.sin((gameTime + partialTick) * 0.09 + bobPhase);
        } else {
            // 1-block Ars Nouveau containment jar (interior ~0.78 wide x 0.72 tall)
            scale = Math.min(0.68F / w, 0.56F / h);
            scale = Math.max(0.35F, Math.min(0.85F, scale));
            baseY = 0.22;
            bob = 0.035 * Math.sin((gameTime + partialTick) * 0.13 + bobPhase);
        }

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        poseStack.pushPose();
        try {
            poseStack.translate(0.5, baseY + bob, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(yRotDeg));
            poseStack.scale(scale, scale, scale);
            dispatcher.setRenderShadow(false);
            dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, partialTick, poseStack, bufferSource, packedLight);
        } catch (Throwable ignored) {
            // Never crash rendering if a modded entity renderer expects extra state
        } finally {
            dispatcher.setRenderShadow(true);
            poseStack.popPose();
        }
    }
}
