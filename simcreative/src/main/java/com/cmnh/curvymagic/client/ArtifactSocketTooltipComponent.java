package com.cmnh.curvymagic.client;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Tooltip payload carrying the 5 L2Artifact weapon sockets (Head, Necklace, Bracelet, Belt, Body)
 * rendered using Apotheosis-style 9x9 socket frames with miniature item icons inside.
 */
public record ArtifactSocketTooltipComponent(ItemStack[] slots, boolean detailed) implements TooltipComponent {}
