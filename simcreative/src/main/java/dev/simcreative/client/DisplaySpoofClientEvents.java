package dev.simcreative.client;

import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Pairs F3 debug overlay and TitleScreen render scopes onto NeoForge's client event bus so
 * DisplaySpoofHelper is active strictly during F3 and Main Menu rendering, with zero risk
 * of leaking into gameplay HUDs, tooltips, JEI, or quest screens.
 */
public final class DisplaySpoofClientEvents {
    private static boolean registered;

    private DisplaySpoofClientEvents() { }

    public static void register() {
        if (registered) return;
        registered = true;

        var bus = NeoForge.EVENT_BUS;

        // 1) F3 Debug Overlay (covers Vanilla F3, BetterF3, and any custom DEBUG_OVERLAY handlers)
        bus.addListener(EventPriority.HIGHEST, false, RenderGuiLayerEvent.Pre.class, event -> {
            if (VanillaGuiLayers.DEBUG_OVERLAY.equals(event.getName())) {
                DisplaySpoofHelper.setDebugOverlayActive(true);
            }
        });
        // If another mod cancels DEBUG_OVERLAY during Pre, immediately turn off the scope
        // before subsequent HUD layers render (since Post will not fire for canceled layers).
        bus.addListener(EventPriority.LOWEST, true, RenderGuiLayerEvent.Pre.class, event -> {
            if (VanillaGuiLayers.DEBUG_OVERLAY.equals(event.getName()) && event.isCanceled()) {
                DisplaySpoofHelper.setDebugOverlayActive(false);
            }
        });
        bus.addListener(EventPriority.LOWEST, false, RenderGuiLayerEvent.Post.class, event -> {
            if (VanillaGuiLayers.DEBUG_OVERLAY.equals(event.getName())) {
                DisplaySpoofHelper.setDebugOverlayActive(false);
            }
        });
        // Failsafe at the end of the entire HUD frame
        bus.addListener(EventPriority.LOWEST, false, RenderGuiEvent.Post.class, event ->
                DisplaySpoofHelper.setDebugOverlayActive(false));

        // 2) Rewrite vanilla / NeoForge / BetterF3 MiscLeft & MiscRight debug lines directly
        bus.addListener(EventPriority.LOWEST, false, CustomizeGuiOverlayEvent.DebugText.class, event -> {
            DisplaySpoofHelper.spoofList(event.getLeft());
            DisplaySpoofHelper.spoofList(event.getRight());
        });

        // 3) Main Menu (TitleScreen) — wraps FancyMenu Pre, TitleScreen.render, and FancyMenu Post
        bus.addListener(EventPriority.HIGHEST, false, ScreenEvent.Render.Pre.class, event ->
                DisplaySpoofHelper.setTitleScreenActive(event.getScreen() instanceof TitleScreen));
        bus.addListener(EventPriority.LOWEST, false, ScreenEvent.Render.Post.class, event -> {
            if (event.getScreen() instanceof TitleScreen) {
                DisplaySpoofHelper.setTitleScreenActive(false);
            }
        });

        // 4) Tick-level failsafe so scopes can never get stuck after an unexpected render exception
        bus.addListener(ClientTickEvent.Pre.class, event -> DisplaySpoofHelper.clearScopes());
    }
}
