package dev.simcreative.domain;

import net.minecraft.client.Minecraft;

/** Client-only bridge so server-side ModNetwork never directly loads Minecraft Screen classes. */
public final class DomainClientBridge {
    private DomainClientBridge() { }

    public static void openLobby(DomainLobbyPayload.OpenLobby payload) {
        Minecraft.getInstance().setScreen(new DomainLobbyScreen(payload));
    }

    public static void openBlessing(DomainBlessingPayload.Offer payload) {
        Minecraft mc = Minecraft.getInstance();
        // Empty blessingIds list is the server's confirmation to close the blessing screen
        if (payload == null || payload.blessingIds().isEmpty()) {
            if (mc.screen instanceof DomainBlessingScreen) {
                mc.setScreen(null);
            }
            return;
        }
        mc.setScreen(new DomainBlessingScreen(payload));
    }

    public static void openAutoGate(AutoDomainPayload.OpenScreen payload) {
        Minecraft.getInstance().setScreen(new AutoDomainGateScreen(payload));
    }
}
