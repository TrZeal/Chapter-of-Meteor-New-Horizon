package com.cmnh.curvymagic.bridge;

import com.lowdragmc.lowdraglib2.LDLib2;
import com.lowdragmc.lowdraglib2.client.renderer.IRenderer;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * Dedicated-server-safe factory for KubeJS startup scripts to attach
 * {@link com.cmnh.curvymagic.client.AdaptiveHatchRenderer} to MBD2 part
 * machines without loading client-only classes on a dedicated server.
 */
public final class Mbd2HatchRendererBridge {
    private Mbd2HatchRendererBridge() {}

    public static Supplier<IRenderer> create(String fallbackModelId, String overlayCubeModelId) {
        final ResourceLocation fallbackRl = ResourceLocation.parse(fallbackModelId);
        final ResourceLocation overlayRl = ResourceLocation.parse(overlayCubeModelId);
        return () -> {
            if (!LDLib2.isClient()) {
                return IRenderer.EMPTY;
            }
            return ClientFactory.create(fallbackRl, overlayRl);
        };
    }

    private static final class ClientFactory {
        private static IRenderer create(ResourceLocation fallbackRl, ResourceLocation overlayRl) {
            return new com.cmnh.curvymagic.client.AdaptiveHatchRenderer(fallbackRl, overlayRl);
        }
    }
}
