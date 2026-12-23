package dev.simcreative;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Utility commands: reload configs, inspect the loaded authority network. Cards bind by right-clicking. */
public final class ModCommands {
    private ModCommands() { }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("simcreative")
                .then(Commands.literal("reload").requires(source -> source.hasPermission(2)).executes(ctx -> {
                    UnitTierConfig.reload();
                    GameplayConfig.reload();
                    AuthorityService.refreshOnline(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.reloaded"), true);
                    return 1;
                }))
                .then(Commands.literal("stats").requires(source -> source.hasPermission(2)).executes(ctx -> {
                    int drives = 0;
                    int online = 0;
                    int unlocked = 0;
                    int pending = 0;
                    int abilities = 0;
                    int creativeUnits = 0;
                    Set<UUID> bound = new HashSet<>();
                    for (AuthorityDriveBlockEntity drive : AuthorityDriveBlockEntity.loaded()) {
                        drives++;
                        if (drive.isOperational()) online++;
                        ItemStack card = drive.getItem(AuthorityDriveBlockEntity.CARD_SLOT);
                        if (card.getItem() instanceof ModItems.BindingCardItem) bound.addAll(DiskData.boundUuids(card));
                        for (int slot = 0; slot < AuthorityDriveBlockEntity.UNIT_SLOTS; slot++) {
                            ItemStack unit = drive.getItem(slot);
                            if (unit.getItem() instanceof ModItems.CreativeUnitItem) {
                                creativeUnits++;
                            } else if (unit.getItem() instanceof ModItems.GeneralDiskItem) {
                                unlocked += DiskData.entries(unit).size();
                                pending += DiskData.learned(unit).size();
                            } else if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                                abilities += DiskData.entries(unit).size();
                            }
                        }
                    }
                    final int fDrives = drives;
                    final int fOnline = online;
                    final int fBound = bound.size();
                    final int fUnlocked = unlocked;
                    final int fPending = pending;
                    final int fAbilities = abilities;
                    final int fCreative = creativeUnits;
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.stats",
                            fDrives, fOnline, fBound, fUnlocked, fPending, fAbilities, fCreative), false);
                    return 1;
                })));
    }
}
