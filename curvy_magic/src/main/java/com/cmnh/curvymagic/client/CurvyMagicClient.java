package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.MagicPipeConfig;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class CurvyMagicClient {
    private static final ResourceLocation MANA_STILL =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "block/mana_still");
    private static final ResourceLocation SOURCE_STILL =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "block/source_still");

    private CurvyMagicClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(CurvyMagicClient::onRegisterClientExtensions);
        NeoForge.EVENT_BUS.addListener(CurvyMagicClient::onItemTooltip);
        WanjiPortalRenderer.init();
        AstralRiftPortalRenderer.init();
        if (ModList.get().isLoaded("mbd2")) {
            CmnhModernUITheme.init();
            NailongBellyBeamRenderer.init();
            GreenhouseCropRenderer.init();
        }
    }

    private static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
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
