package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Autonomous Astral Domain Raider Bot (simcreative:domain_bot):
 * Placed inside any container within 3 blocks of an Automated Domain Gate to automatically
 * clear the selected domain without being consumed; stacking up to 8 bots speeds up runs
 * and upgrades rewards to 3-star full sets.
 */
public final class DomainBotItem extends Item {
    public DomainBotItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.simcreative.domain_bot.desc1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.simcreative.domain_bot.desc2").withStyle(ChatFormatting.GRAY));
    }
}
