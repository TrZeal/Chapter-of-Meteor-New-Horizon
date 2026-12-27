package dev.simcreative;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Standalone tooltip data component showing recorded item icons on a Creative Resource Unit. */
public record DiskTooltipComponent(List<ItemStack> items, int overflow) implements TooltipComponent {
    public DiskTooltipComponent {
        items = List.copyOf(items);
        overflow = Math.max(0, overflow);
    }
}
