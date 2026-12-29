package com.cmnh.curvymagic.bridge;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Guarantees permanent inheritance & live-storage resizing of the Backpack Plus attribute across:
 * <ul>
 *   <li>Smithing Table Backpack Plus upgrades (applied immediately once taken out of the output slot)</li>
 *   <li>Crafting Table tier upgrades (Leather -> Copper/Iron -> Gold -> Diamond)</li>
 *   <li>Smithing Table tier upgrades (Diamond -> Netherite)</li>
 *   <li>Placed-and-broken backpacks & backpacks held in inventory / cursor</li>
 * </ul>
 */
public final class BackpackPlusEvents {
    private static boolean registered = false;

    private BackpackPlusEvents() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, BackpackPlusEvents::onItemCrafted);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, BackpackPlusEvents::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, BackpackPlusEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(BackpackPlusEvents::onPlayerTick);
    }

    private static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (player == null || player.level().isClientSide()) return;
        ItemStack output = event.getCrafting();
        if (!BackpackPlusHelper.isBackpack(output)) return;

        boolean inherited = BackpackPlusHelper.hasBackpackPlus(output);
        if (!inherited) {
            Container matrix = event.getInventory();
            for (int i = 0; i < matrix.getContainerSize(); i++) {
                ItemStack ing = matrix.getItem(i);
                if (BackpackPlusHelper.hasBackpackPlus(ing)) {
                    inherited = true;
                    break;
                }
            }
        }
        if (inherited) {
            BackpackPlusHelper.applyBackpackPlus(output, true);
        }
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player == null || player.level().isClientSide()) return;
        BackpackPlusHelper.ensureInherited(event.getItemStack());
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player == null || player.level().isClientSide()) return;
        BackpackPlusHelper.ensureInherited(event.getItemStack());
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        // Check cursor every tick so backpacks just taken from a Smithing Table resize immediately
        ItemStack carried = player.containerMenu.getCarried();
        if (BackpackPlusHelper.isBackpack(carried)) {
            BackpackPlusHelper.ensureInherited(carried);
        }

        if ((player.tickCount & 3) != 0) return;

        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (BackpackPlusHelper.isBackpack(stack)) {
                BackpackPlusHelper.ensureInherited(stack);
            }
        }
    }
}
