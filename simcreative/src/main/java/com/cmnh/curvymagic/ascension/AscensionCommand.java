package com.cmnh.curvymagic.ascension;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Registers Dimensional Ascension commands under {@code /cmnh}:
 * <ul>
 *   <li>{@code /cmnh return} — player-accessible emergency return without arguments or vehicle transport.</li>
 *   <li>{@code /cmnh ascension status [player]} — OP level 2 status summary.</li>
 * </ul>
 */
public final class AscensionCommand {
    @FunctionalInterface
    public interface ReturnHandler {
        int executeEmergencyReturn(ServerPlayer player);
    }

    @FunctionalInterface
    public interface StatusHandler {
        int printStatus(CommandSourceStack src, @Nullable ServerPlayer target);
    }

    public static volatile ReturnHandler returnHandler;
    public static volatile StatusHandler statusHandler;

    private static volatile boolean registered = false;

    private AscensionCommand() {}

    public static void registerEvents() {
        if (registered) {
            return;
        }
        registered = true;
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> register(e.getDispatcher()));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("cmnh")
                .then(Commands.literal("return")
                    .executes(AscensionCommand::executeReturn))
                .then(Commands.literal("ascension")
                    .requires(src -> src.hasPermission(2))
                    .then(Commands.literal("status")
                        .executes(ctx -> executeStatus(ctx.getSource(), null))
                        .then(Commands.argument("player", EntityArgument.player())
                            .executes(AscensionCommand::executeStatusForPlayer))))
        );
    }

    private static int executeReturn(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("§c该命令仅允许玩家本人执行。"));
            return 0;
        }
        if (!player.isAlive() || player.isRemoved()) {
            source.sendFailure(Component.literal("§c当前状态无法执行紧急回程。"));
            return 0;
        }
        if (player.isPassenger() || player.isVehicle()) {
            source.sendFailure(Component.literal("§c请先离开载具后再执行 /cmnh return。"));
            return 0;
        }
        ReturnHandler handler = returnHandler;
        if (handler == null) {
            source.sendFailure(Component.literal("§c维度飞升紧急回程服务尚未就绪。"));
            return 0;
        }
        return handler.executeEmergencyReturn(player);
    }

    private static int executeStatusForPlayer(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        return executeStatus(ctx.getSource(), target);
    }

    private static int executeStatus(CommandSourceStack source, @Nullable ServerPlayer target) {
        StatusHandler handler = statusHandler;
        if (handler == null) {
            source.sendFailure(Component.literal("§c维度飞升状态查询服务尚未就绪。"));
            return 0;
        }
        return handler.printStatus(source, target);
    }
}
