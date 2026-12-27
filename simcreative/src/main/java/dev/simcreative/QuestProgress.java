package dev.simcreative;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Hidden witnesses for the curated FTB Quests endgame. They are awarded only
 * by real gameplay paths: a successful activation, a successful ability-card
 * write, taking an item from an authorized terminal, and crafting the general
 * creative unit. Ordinary progression statistics remain unchanged.
 */
public final class QuestProgress {
    public static final ResourceLocation ACTIVATION_SUCCESS =
            advancement("quest/activation_success");
    public static final ResourceLocation ACTIVATION_RESET =
            advancement("quest/activation_reset");
    public static final ResourceLocation ABILITY_WRITTEN =
            advancement("quest/ability_written");
    public static final ResourceLocation TERMINAL_TAKE =
            advancement("quest/terminal_take");
    public static final ResourceLocation GENERAL_CREATIVE_CRAFTED =
            advancement("quest/general_creative_crafted");

    private static final double WITNESS_RADIUS = 32.0;

    private QuestProgress() { }

    private static ResourceLocation advancement(String path) {
        return ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, path);
    }

    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getCrafting().is(ModRegistry.CREATIVE_UNIT.get())) {
            award(player, GENERAL_CREATIVE_CRAFTED);
        }
    }

    /** The port has no owner, so the nearest player in its 32-block feedback radius receives the witness. */
    public static void activationSucceeded(ServerLevel level, BlockPos pos) {
        awardNearest(level, pos, ACTIVATION_SUCCESS);
    }

    public static void activationReset(ServerLevel level, BlockPos pos) {
        awardNearest(level, pos, ACTIVATION_RESET);
    }

    public static void abilityWritten(ServerLevel level, BlockPos pos) {
        awardNearest(level, pos, ABILITY_WRITTEN);
    }

    public static void terminalItemTaken(ServerPlayer player) {
        award(player, TERMINAL_TAKE);
    }

    private static void awardNearest(ServerLevel level, BlockPos pos, ResourceLocation id) {
        ServerPlayer nearest = null;
        double best = WITNESS_RADIUS * WITNESS_RADIUS;
        for (ServerPlayer player : level.players()) {
            double distance = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (distance <= best) {
                best = distance;
                nearest = player;
            }
        }
        if (nearest != null) award(nearest, id);
    }

    private static void award(ServerPlayer player, ResourceLocation id) {
        if (player.getServer() == null) return;
        var holder = player.getServer().getAdvancements().get(id);
        if (holder != null) player.getAdvancements().award(holder, "witness");
    }
}
