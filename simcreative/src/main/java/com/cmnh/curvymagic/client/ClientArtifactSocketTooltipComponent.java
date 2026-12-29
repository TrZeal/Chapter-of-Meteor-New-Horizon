package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.bridge.ArtifactInlayBridge;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;

/**
 * Renders weapon-socketed L2Artifacts in the exact visual style of Apotheosis's
 * {@code SocketTooltipRenderer}: 9x9 {@code apotheosis:textures/gui/socket.png} frames with
 * 0.5x scaled item icons inside and aligned stat descriptions on the right.
 */
public final class ClientArtifactSocketTooltipComponent implements ClientTooltipComponent {
    private static final ResourceLocation APOTH_SOCKET =
        ResourceLocation.fromNamespaceAndPath("apotheosis", "textures/gui/socket.png");

    private record Row(ItemStack icon, boolean drawSocket, Component text, int indentX) {}

    private final List<Row> rows;
    private final int spacing;
    private final boolean useApothTexture;

    public ClientArtifactSocketTooltipComponent(ArtifactSocketTooltipComponent comp) {
        this.spacing = Minecraft.getInstance().font.lineHeight + 2;
        this.useApothTexture = ModList.get().isLoaded("apotheosis");
        this.rows = new ArrayList<>();
        ItemStack[] slots = comp.slots();
        for (int i = 0; i < slots.length; i++) {
            ItemStack st = slots[i] == null ? ItemStack.EMPTY : slots[i];
            Component summary = ArtifactInlayBridge.buildSocketSummary(st, i);
            this.rows.add(new Row(st, true, summary, 12));
            if (comp.detailed() && !st.isEmpty()) {
                for (Component sub : ArtifactInlayBridge.buildSocketSubStats(st)) {
                    this.rows.add(new Row(ItemStack.EMPTY, false, sub, 18));
                }
            }
        }
    }

    @Override
    public int getHeight() {
        return this.spacing * this.rows.size();
    }

    @Override
    public int getWidth(Font font) {
        int maxW = 0;
        for (Row r : this.rows) {
            maxW = Math.max(maxW, font.width(r.text) + r.indentX);
        }
        return maxW;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics gfx) {
        int cy = y;
        for (Row r : this.rows) {
            if (r.drawSocket) {
                if (this.useApothTexture) {
                    gfx.blit(APOTH_SOCKET, x, cy, 0, 0, 0, 9, 9, 9, 9);
                } else {
                    gfx.fill(x, cy, x + 9, cy + 9, 0xFF2B2338);
                    gfx.fill(x, cy, x + 9, cy + 1, 0xFFB89652);
                    gfx.fill(x, cy + 8, x + 9, cy + 9, 0xFFB89652);
                    gfx.fill(x, cy, x + 1, cy + 9, 0xFFB89652);
                    gfx.fill(x + 8, cy, x + 9, cy + 9, 0xFFB89652);
                }
                if (!r.icon.isEmpty()) {
                    PoseStack pose = gfx.pose();
                    pose.pushPose();
                    pose.scale(0.5F, 0.5F, 1.0F);
                    gfx.renderFakeItem(r.icon, 2 * x + 1, 2 * cy + 1);
                    pose.popPose();
                }
            }
            cy += this.spacing;
        }
    }

    @Override
    public void renderText(Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffer) {
        int cy = y;
        for (Row r : this.rows) {
            font.drawInBatch(
                r.text,
                x + r.indentX,
                cy + 1,
                0xAABBCC,
                true,
                matrix,
                buffer,
                Font.DisplayMode.NORMAL,
                0,
                15728880
            );
            cy += this.spacing;
        }
    }
}
