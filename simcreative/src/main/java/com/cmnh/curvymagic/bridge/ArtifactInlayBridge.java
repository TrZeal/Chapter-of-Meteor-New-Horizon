package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.google.common.collect.Multimap;
import dev.xkmc.l2artifacts.content.core.ArtifactStats;
import dev.xkmc.l2artifacts.content.core.BaseArtifact;
import dev.xkmc.l2artifacts.content.core.StatEntry;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * Isolated soft bridge into L2Artifacts ({@code l2artifacts}).
 * Only class-loaded when {@code ModList.get().isLoaded("l2artifacts")} is true.
 */
public final class ArtifactInlayBridge {
    private static final TagKey<Item> TAG_HEAD = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("l2artifacts", "head"));
    private static final TagKey<Item> TAG_NECKLACE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("l2artifacts", "necklace"));
    private static final TagKey<Item> TAG_BRACELET = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("l2artifacts", "bracelet"));
    private static final TagKey<Item> TAG_BELT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("l2artifacts", "belt"));
    private static final TagKey<Item> TAG_BODY = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("l2artifacts", "body"));

    private static final String[] SLOT_LANG_KEYS = {
        "slot.l2artifacts.head",
        "slot.l2artifacts.necklace",
        "slot.l2artifacts.bracelet",
        "slot.l2artifacts.belt",
        "slot.l2artifacts.body"
    };

    private ArtifactInlayBridge() {}

    public static boolean isArtifactItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof BaseArtifact;
    }

    public static int getSlotOrdinal(ItemStack stack) {
        if (!isArtifactItem(stack)) return -1;
        if (stack.is(TAG_HEAD)) return 0;
        if (stack.is(TAG_NECKLACE)) return 1;
        if (stack.is(TAG_BRACELET)) return 2;
        if (stack.is(TAG_BELT)) return 3;
        if (stack.is(TAG_BODY)) return 4;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key != null) {
            String path = key.getPath();
            if (path.contains("_head_")) return 0;
            if (path.contains("_necklace_")) return 1;
            if (path.contains("_bracelet_")) return 2;
            if (path.contains("_belt_")) return 3;
            if (path.contains("_body_")) return 4;
        }
        return -1;
    }

    public static Component getSlotLabelByOrdinal(int ord) {
        if (ord >= 0 && ord < SLOT_LANG_KEYS.length) {
            return Component.translatable(SLOT_LANG_KEYS[ord]);
        }
        return Component.literal(String.valueOf(ord + 1));
    }

    public static Component getSlotLabel(ItemStack stack, int fallbackIndex) {
        int ord = getSlotOrdinal(stack);
        if (ord >= 0 && ord < SLOT_LANG_KEYS.length) {
            return Component.translatable(SLOT_LANG_KEYS[ord]);
        }
        return Component.literal(String.valueOf(fallbackIndex + 1));
    }

    public static Component buildSocketSummary(ItemStack artifact, int slotOrdinal) {
        if (!isArtifactItem(artifact)) {
            return Component.translatable(
                "curvy_magic.tooltip.artifact_socket_empty_slot", getSlotLabelByOrdinal(slotOrdinal)
            ).withStyle(ChatFormatting.GRAY);
        }
        BaseArtifact base = (BaseArtifact) artifact.getItem();
        ChatFormatting rankColor = rankFormatting(base.rank);
        Component slotName = getSlotLabelByOrdinal(slotOrdinal);
        MutableComponent line = Component.literal("[")
            .withStyle(ChatFormatting.DARK_GRAY)
            .append(slotName.copy().withStyle(ChatFormatting.GRAY))
            .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
            .append(artifact.getHoverName().copy().withStyle(rankColor));
        try {
            Optional<ArtifactStats> opt = BaseArtifact.getStats(artifact);
            if (opt.isPresent()) {
                ArtifactStats stats = opt.get();
                line.append(Component.literal(" +" + stats.level()).withStyle(ChatFormatting.YELLOW));
                if (stats.main_stat() != null && stats.main_stat().type() != null && stats.main_stat().type().isBound()) {
                    line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(stats.main_stat().getTooltip(null));
                }
                int subCount = stats.sub_stats() == null ? 0 : stats.sub_stats().size();
                if (subCount > 0) {
                    line.append(Component.translatable("curvy_magic.tooltip.artifact_inlay_sub_count", subCount)
                        .withStyle(ChatFormatting.GRAY));
                }
            }
        } catch (Throwable ignored) {
        }
        return line;
    }

    public static java.util.List<Component> buildSocketSubStats(ItemStack artifact) {
        java.util.List<Component> out = new java.util.ArrayList<>();
        if (!isArtifactItem(artifact)) return out;
        try {
            Optional<ArtifactStats> opt = BaseArtifact.getStats(artifact);
            if (opt.isEmpty()) return out;
            ArtifactStats stats = opt.get();
            if (stats.sub_stats() != null) {
                for (StatEntry sub : stats.sub_stats()) {
                    if (sub != null && sub.type() != null && sub.type().isBound()) {
                        out.add(sub.getTooltip(null));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static boolean isIdentifiedArtifact(ItemStack stack) {
        if (!isArtifactItem(stack)) return false;
        try {
            Optional<ArtifactStats> opt = BaseArtifact.getStats(stack);
            if (opt.isEmpty()) return false;
            ArtifactStats stats = opt.get();
            return stats.main_stat() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void applySocketModifiers(List<ItemStack> sockets, ItemAttributeModifierEvent event) {
        for (int i = 0; i < sockets.size(); i++) {
            ItemStack art = sockets.get(i);
            if (!isArtifactItem(art)) continue;
            try {
                Optional<ArtifactStats> opt = BaseArtifact.getStats(art);
                if (opt.isEmpty()) continue;
                ArtifactStats stats = opt.get();
                if (stats.main_stat() == null) continue;
                int slotOrd = getSlotOrdinal(art);
                ResourceLocation baseId = ResourceLocation.fromNamespaceAndPath(
                    CurvyMagicMod.MODID, "weapon_artifact_" + (slotOrd >= 0 ? slotOrd : i)
                );
                Multimap<Holder<Attribute>, AttributeModifier> attrs = stats.buildAttributes(baseId);
                for (Map.Entry<Holder<Attribute>, AttributeModifier> entry : attrs.entries()) {
                    Holder<Attribute> attr = entry.getKey();
                    AttributeModifier mod = entry.getValue();
                    if (attr != null && attr.isBound() && mod != null) {
                        event.addModifier(attr, mod, EquipmentSlotGroup.MAINHAND);
                    }
                }
            } catch (Throwable ignored) {
                // Guard against unbound datapack stat holders during early world load
            }
        }
    }

    public static void appendSocketTooltip(ItemStack artifact, int slotIndex, List<Component> lines, boolean detailed) {
        if (!isArtifactItem(artifact)) return;
        BaseArtifact base = (BaseArtifact) artifact.getItem();
        ChatFormatting rankColor = rankFormatting(base.rank);
        Component slotName = getSlotLabel(artifact, slotIndex);
        try {
            Optional<ArtifactStats> opt = BaseArtifact.getStats(artifact);
            if (opt.isEmpty()) {
                lines.add(Component.literal("  [")
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .append(slotName.copy().withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(artifact.getHoverName().copy().withStyle(rankColor)));
                return;
            }
            ArtifactStats stats = opt.get();
            MutableComponent header = Component.literal("  [")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(slotName.copy().withStyle(ChatFormatting.GRAY))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
                .append(artifact.getHoverName().copy().withStyle(rankColor))
                .append(Component.literal(" +" + stats.level()).withStyle(ChatFormatting.YELLOW));

            if (!detailed) {
                int subCount = stats.sub_stats() == null ? 0 : stats.sub_stats().size();
                if (stats.main_stat() != null && stats.main_stat().type() != null && stats.main_stat().type().isBound()) {
                    header.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(stats.main_stat().getTooltip(null));
                }
                if (subCount > 0) {
                    header.append(Component.translatable("curvy_magic.tooltip.artifact_inlay_sub_count", subCount)
                        .withStyle(ChatFormatting.GRAY));
                }
                lines.add(header);
            } else {
                lines.add(header);
                if (stats.main_stat() != null && stats.main_stat().type() != null && stats.main_stat().type().isBound()) {
                    lines.add(Component.literal("    ").append(stats.main_stat().getTooltip(null)));
                }
                if (stats.sub_stats() != null) {
                    for (StatEntry sub : stats.sub_stats()) {
                        if (sub != null && sub.type() != null && sub.type().isBound()) {
                            lines.add(Component.literal("    ").append(sub.getTooltip(null)));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            lines.add(Component.literal("  [")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(slotName.copy().withStyle(ChatFormatting.GRAY))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
                .append(artifact.getHoverName().copy().withStyle(rankColor)));
        }
    }

    private static ChatFormatting rankFormatting(int rank) {
        return switch (rank) {
            case 1 -> ChatFormatting.WHITE;
            case 2 -> ChatFormatting.GREEN;
            case 3 -> ChatFormatting.AQUA;
            case 4 -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GOLD;
        };
    }
}
