package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * Applies all socketed L2Artifact attribute modifiers dynamically on {@link ItemAttributeModifierEvent}
 * whenever a weapon carrying {@code curvy_magic:weapon_artifacts} is equipped in the main hand.
 */
public final class ArtifactInlayEvents {
    private static boolean registered = false;

    private ArtifactInlayEvents() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(ArtifactInlayEvents::onItemAttributeModifiers);
    }

    private static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !stack.has(CurvyMagicMod.WEAPON_ARTIFACTS.get())) return;
        List<ItemStack> sockets = ArtifactInlayHelper.getSocketedArtifacts(stack);
        if (sockets.isEmpty()) return;
        ArtifactInlayBridge.applySocketModifiers(sockets, event);
    }
}
