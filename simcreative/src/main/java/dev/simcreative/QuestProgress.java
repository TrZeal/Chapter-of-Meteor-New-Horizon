package dev.simcreative;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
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
    public static final ResourceLocation W4_TEAM_PRODUCTION =
            advancement("quest/w4_team_production");

    private static final double WITNESS_RADIUS = 32.0;

    private QuestProgress() { }

    private static ResourceLocation advancement(String path) {
        return ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, path);
    }

    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && !(player instanceof FakePlayer)
                && !player.isSpectator()
                && !event.getCrafting().isEmpty()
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

    public static void w4TeamProductionCompleted(ServerPlayer player) {
        if (player == null || player instanceof FakePlayer || player.isSpectator()) return;
        award(player, W4_TEAM_PRODUCTION);
    }

    public static void revokeW4TeamProduction(ServerPlayer player) {
        if (player == null || player instanceof FakePlayer || player.getServer() == null) return;
        var holder = player.getServer().getAdvancements().get(W4_TEAM_PRODUCTION);
        if (holder != null) {
            player.getAdvancements().revoke(holder, "witness");
        }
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
