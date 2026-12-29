package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Five independent tier keys (I-V) matching the five L2Artifacts ranks (1-5). */
public class DomainKeyItem extends Item {
    private static final ChatFormatting[] TIER_COLORS = {
            ChatFormatting.AQUA,
            ChatFormatting.GREEN,
            ChatFormatting.YELLOW,
            ChatFormatting.LIGHT_PURPLE,
            ChatFormatting.GOLD
    };

    private final int tier;

    public DomainKeyItem(Properties properties, int tier) {
        super(properties);
        this.tier = Math.max(1, Math.min(5, tier));
    }

    public int tier() {
        return tier;
    }

    public ChatFormatting tierColor() {
        return TIER_COLORS[tier - 1];
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(tierColor());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String tierKey = switch (tier) {
            case 1 -> "tooltip.simcreative.domain_key.tier_1";
            case 2 -> "tooltip.simcreative.domain_key.tier_2";
            case 3 -> "tooltip.simcreative.domain_key.tier_3";
            case 4 -> "tooltip.simcreative.domain_key.tier_4";
            default -> "tooltip.simcreative.domain_key.tier_5";
        };
        tooltip.add(Component.translatable(tierKey).withStyle(tierColor()));
        tooltip.add(Component.translatable("tooltip.simcreative.domain_key.usage").withStyle(ChatFormatting.GRAY));
    }
}
