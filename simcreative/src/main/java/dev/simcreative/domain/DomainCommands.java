package dev.simcreative.domain;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

/** Admin & player utility commands for Astral Domains (/cmnhdomain). */
public final class DomainCommands {
    private DomainCommands() { }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("cmnhdomain")
                .then(Commands.literal("reload").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    DomainConfig.reload();
                    int count = DomainConfig.allDomains().size();
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.domain.reloaded", count), true);
                    return count;
                }))
                .then(Commands.literal("list").executes(ctx -> {
                    var defs = DomainConfig.allDomains();
                    var active = DomainManager.activeInstances();
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.domain.list_header",
                            defs.size(), active.size()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
                    for (DomainConfig.DomainDefinition def : defs.values()) {
                        ctx.getSource().sendSuccess(() -> Component.literal(" - " + def.id + " : " + def.name
                                + " [" + def.arena_type + "]").withStyle(ChatFormatting.GRAY), false);
                    }
                    return defs.size();
                }))
                .then(Commands.literal("enter").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("domain_id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(DomainConfig.allDomains().keySet(), builder))
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "domain_id");
                                    DomainConfig.DomainDefinition def = DomainConfig.getDomain(id);
                                    int defaultTier = (def != null && def.category == DomainConfig.DomainCategory.BOSS)
                                            ? DomainConfig.BOSS_MIN_TIER : 1;
                                    return executeEnter(ctx.getSource().getPlayerOrException(), id, defaultTier);
                                })
                                .then(Commands.argument("tier", IntegerArgumentType.integer(1, 5))
                                        .executes(ctx -> executeEnter(ctx.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(ctx, "domain_id"),
                                                IntegerArgumentType.getInteger(ctx, "tier"))))))
                .then(Commands.literal("finish").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
                    if (inst == null) {
                        ctx.getSource().sendFailure(Component.translatable("commands.simcreative.domain.not_in_domain"));
                        return 0;
                    }
                    DomainManager.triggerVictory(ctx.getSource().getServer(), inst);
                    return 1;
                }))
                .then(Commands.literal("time").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 3600)).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            DomainInstance inst = DomainManager.getByLevel(sp.serverLevel());
                            if (inst == null) {
                                ctx.getSource().sendFailure(Component.translatable("commands.simcreative.domain.not_in_domain"));
                                return 0;
                            }
                            int sec = IntegerArgumentType.getInteger(ctx, "seconds");
                            inst.setCombatRemainingSeconds(sec);
                            ctx.getSource().sendSuccess(() -> Component.translatable("commands.simcreative.domain.time_set", sec), true);
                            return 1;
                        })))
                .then(Commands.literal("leave").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    if (!DomainManager.leaveDomain(sp)) {
                        ctx.getSource().sendFailure(Component.translatable("commands.simcreative.domain.not_in_domain"));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("accept").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    if (!DomainPartyHelper.acceptInvite(sp)) {
                        ctx.getSource().sendFailure(Component.translatable("commands.simcreative.domain.no_invite"));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("decline").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    if (!DomainPartyHelper.declineInvite(sp)) {
                        ctx.getSource().sendFailure(Component.translatable("commands.simcreative.domain.no_invite"));
                        return 0;
                    }
                    return 1;
                })));
    }

    private static int executeEnter(ServerPlayer player, String domainId, int tier) {
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
        if (def != null && !DomainConfig.isTierAllowed(def, tier)) {
            player.sendSystemMessage(Component.translatable("message.simcreative.domain.boss_tier_v_only")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        DomainInstance inst = DomainManager.startDomain(player.getServer(), player, List.of(player), domainId, tier);
        return inst != null ? 1 : 0;
    }
}
