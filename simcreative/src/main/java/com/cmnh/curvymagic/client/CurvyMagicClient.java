package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.MagicPipeConfig;
import com.cmnh.curvymagic.bridge.ArtifactInlayHelper;
import com.cmnh.curvymagic.bridge.BackpackPlusHelper;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class CurvyMagicClient {
    private static final ResourceLocation MANA_STILL =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "block/mana_still");
    private static final ResourceLocation SOURCE_STILL =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "block/source_still");
    private static final Component ARTIFACT_SOCKET_MARKER =
        Component.literal("__cmnh_artifact_sockets_marker__");

    private CurvyMagicClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(CurvyMagicClient::onRegisterClientExtensions);
        modBus.addListener(CurvyMagicClient::onRegisterRenderers);
        modBus.addListener(CurvyMagicClient::onRegisterRenderBuffers);
        modBus.addListener(CurvyMagicClient::onRegisterTooltipComponents);
        NeoForge.EVENT_BUS.addListener(CurvyMagicClient::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(CurvyMagicClient::onGatherTooltipComponents);
        WanjiPortalRenderer.init();
        AstralRiftPortalRenderer.init();
        DimensionalRiftRenderer.init(modBus);
        RocketShieldRenderer.init(modBus);
        if (ModList.get().isLoaded("mbd2")) {
            CmnhModernUITheme.init();
            NailongBellyBeamRenderer.init();
            GreenhouseCropRenderer.init();
            MultiblockEffectsRenderer.init();
        }
    }

    private static void onRegisterTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ArtifactSocketTooltipComponent.class, ClientArtifactSocketTooltipComponent::new);
    }

    /**
     * Registers dedicated fixed buffers for RenderTypes used by CMNH world renderers
     * (including locked {@link GreenhouseCropRenderer} and {@link MultiblockEffectsRenderer})
     * so concurrent/interleaved {@code getBuffer(...)} calls never flush a shared BufferBuilder.
     */
    public static void onRegisterRenderBuffers(RegisterRenderBuffersEvent event) {
        registerFixedBufferSafely(event, RenderType.debugQuads());
        registerFixedBufferSafely(event, RenderType.lightning());
        registerFixedBufferSafely(event, MultiblockEffectsRenderer.VOXEL_CUBE_RENDER_TYPE);
        registerFixedBufferSafely(event, MultiblockEffectsRenderer.BLOCK_PART_RENDER_TYPE);
        DimensionalRiftRenderer.onRegisterRenderBuffers(event);
        RocketShieldRenderer.onRegisterRenderBuffers(event);
    }

    private static void registerFixedBufferSafely(RegisterRenderBuffersEvent event, RenderType renderType) {
        try {
            event.registerRenderBuffer(renderType);
        } catch (IllegalStateException | IllegalArgumentException ignored) {
            // Already registered by vanilla RenderBuffers or another mod
        }
    }

    private static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        if (!ModList.get().isLoaded("l2artifacts")) return;
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || ArtifactInlayHelper.getSocketCount(stack) <= 0) return;

        List<Either<FormattedText, TooltipComponent>> list = event.getTooltipElements();
        for (int i = 0; i < list.size(); i++) {
            Optional<FormattedText> left = list.get(i).left();
            if (left.isPresent() && left.get() instanceof Component comp && comp.contains(ARTIFACT_SOCKET_MARKER)) {
                ItemStack[] slots = ArtifactInlayHelper.getSocketsBySlot(stack);
                list.set(i, Either.right(new ArtifactSocketTooltipComponent(slots, Screen.hasShiftDown())));
                break;
            }
        }
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CurvyMagicMod.JARRED_MOB_BE.get(), JarredMobRenderer::new);
    }

    private static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return JarredMobItemRenderer.getInstance();
            }
        }, CurvyMagicMod.JARRED_BOOKWYRM_ITEM.get(), CurvyMagicMod.JARRED_SPIRIT_ITEM.get());

        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return MANA_STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return MANA_STILL;
            }

            @Override
            public int getTintColor() {
                return 0xFFFFFFFF;
            }
        }, CurvyMagicMod.MANA_TYPE.get());

        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return SOURCE_STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return SOURCE_STILL;
            }

            @Override
            public int getTintColor() {
                return 0xFFFFFFFF;
            }
        }, CurvyMagicMod.SOURCE_TYPE.get());
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        BackpackPlusHelper.TierSpec bpTier = BackpackPlusHelper.getTier(event.getItemStack());
        if (bpTier != null) {
            List<Component> lines = event.getToolTip();
            int insertAt = Math.min(1, lines.size());
            if (BackpackPlusHelper.hasBackpackPlus(event.getItemStack())) {
                int inv = Math.max(BackpackPlusHelper.getRecordedInvSlots(event.getItemStack(), bpTier.plusInvSlots()), bpTier.plusInvSlots());
                int upg = Math.max(BackpackPlusHelper.getRecordedUpgSlots(event.getItemStack(), bpTier.plusUpgSlots()), bpTier.plusUpgSlots());
                lines.add(insertAt, Component.translatable(
                    "curvy_magic.tooltip.backpack_plus_active", inv, upg
                ).withStyle(ChatFormatting.GOLD));
            } else {
                lines.add(insertAt, Component.translatable(
                    "curvy_magic.tooltip.backpack_plus_available", bpTier.plusInvSlots(), bpTier.plusUpgSlots()
                ).withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }

        if (ModList.get().isLoaded("l2artifacts")) {
            ItemStack stack = event.getItemStack();
            int count = ArtifactInlayHelper.getSocketCount(stack);
            if (count > 0) {
                List<Component> lines = event.getToolTip();
                boolean detailed = event.getFlags().hasShiftDown();
                List<Component> block = new ArrayList<>();
                block.add(Component.translatable(
                    "curvy_magic.tooltip.artifact_inlay_header",
                    count, ArtifactInlayHelper.MAX_SOCKETS
                ).withStyle(ChatFormatting.LIGHT_PURPLE));
                block.add(ARTIFACT_SOCKET_MARKER);
                block.add(Component.translatable(
                    detailed
                        ? "curvy_magic.tooltip.artifact_inlay_extract_hint"
                        : "curvy_magic.tooltip.artifact_inlay_shift_hint"
                ).withStyle(ChatFormatting.DARK_GRAY));
                int insertAt = Math.min(1, lines.size());
                lines.addAll(insertAt, block);
                return;
            } else if (event.getFlags().hasShiftDown() && ArtifactInlayHelper.isInlayableWeapon(stack)) {
                List<Component> lines = event.getToolTip();
                int insertAt = Math.min(1, lines.size());
                lines.add(insertAt, Component.translatable(
                    "curvy_magic.tooltip.artifact_inlay_empty", ArtifactInlayHelper.MAX_SOCKETS
                ).withStyle(ChatFormatting.DARK_GRAY));
                return;
            }
        }

        ResourceLocation key = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (key == null || !"curvy_pipes".equals(key.getNamespace())) {
            return;
        }
        MagicPipeConfig.PipeInfo info = MagicPipeConfig.PIPE_INFO.get(key.getPath());
        if (info == null) {
            return;
        }

        List<Component> lines = event.getToolTip();
        // Replace Curvy Pipes' generic "mB/t" unit line with Mana/t or Source/t
        for (int i = 1; i < lines.size(); i++) {
            String raw = lines.get(i).getString();
            if (raw.contains("mB/t") || raw.contains("mB")) {
                lines.set(i, Component.translatable(
                    info.isMana() ? "curvy_magic.tooltip.mana_rate" : "curvy_magic.tooltip.source_rate",
                    info.displayRate()
                ).withStyle(info.isMana() ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE));
                break;
            }
        }

        int insertAt = Math.min(1, lines.size());
        lines.add(insertAt, Component.translatable(
            info.isMana() ? "curvy_magic.tooltip.mana_pipe" : "curvy_magic.tooltip.source_pipe"
        ).withStyle(info.isMana() ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable(
            info.isMana() ? "curvy_magic.tooltip.mana_targets" : "curvy_magic.tooltip.source_targets"
        ).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("curvy_magic.tooltip.isolated").withStyle(ChatFormatting.DARK_GRAY));
    }
}
