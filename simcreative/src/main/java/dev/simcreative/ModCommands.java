package dev.simcreative;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Utility commands: reload configs, inspect the active Nailong authority cores. */
public final class ModCommands {
    private ModCommands() { }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("simcreative")
                .then(Commands.literal("reload").requires(source -> source.hasPermission(2)).executes(ctx -> {
                    boolean tierOk = UnitTierConfig.reload();
                    GameplayConfig.reload();
                    PacketDistributor.sendToAllPlayers(UnitTierConfig.toClientPayload());
                    AuthorityService.refreshOnline(ctx.getSource().getServer());
                    if (tierOk) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.reloaded"), true);
                    } else {
                        ctx.getSource().sendFailure(Component.translatable("commands.simcreative.reload_tier_failed"));
                    }
                    return tierOk ? 1 : 0;
                }))
                .then(Commands.literal("stats").requires(source -> source.hasPermission(2)).executes(ctx -> {
                    int cores = 0;
                    int online = 0;
                    int unlocked = 0;
                    int pending = 0;
                    int abilities = 0;
                    int creativeUnits = 0;
                    Set<UUID> bound = new HashSet<>();
                    for (AuthorityService.ExternalNodeSnapshot snap
                            : AuthorityService.collectExternalNodes(ctx.getSource().getServer())) {
                        cores++;
                        if (snap.online()) online++;
                        bound.addAll(snap.boundPlayers());
                        for (ItemStack unit : snap.units()) {
                            if (unit == null || unit.isEmpty()) continue;
                            if (snap.resourceNode() && unit.getItem() instanceof ModItems.CreativeUnitItem) {
                                creativeUnits++;
                            } else if (snap.resourceNode() && unit.getItem() instanceof ModItems.GeneralDiskItem) {
                                unlocked += DiskData.entries(unit).size();
                                pending += DiskData.learned(unit).size();
                            } else if (!snap.resourceNode() && unit.getItem() instanceof ModItems.AbilityUnitItem) {
                                abilities += DiskData.entries(unit).size();
                            }
                        }
                    }
                    final int fCores = cores;
                    final int fOnline = online;
                    final int fBound = bound.size();
                    final int fUnlocked = unlocked;
                    final int fPending = pending;
                    final int fAbilities = abilities;
                    final int fCreative = creativeUnits;
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.stats",
                            fCores, fOnline, fBound, fUnlocked, fPending, fAbilities, fCreative), false);
                    return 1;
                })));
    }
}
