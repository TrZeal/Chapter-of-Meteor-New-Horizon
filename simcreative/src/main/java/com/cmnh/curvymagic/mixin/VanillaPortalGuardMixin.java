package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.ascension.AscensionConstants;
import com.cmnh.curvymagic.ascension.AscensionFlightService;
import com.cmnh.curvymagic.ascension.DimensionGateGuard;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts vanilla Nether Portal, End Portal, and End Gateway {@code entityInside} before
 * {@code setAsInsidePortal} / {@code changeDimension} can trigger. Preserves Ender Dragon fight
 * initialization, obsidian spawn platform, and Eye of Ender locating while forbidding unlicensed
 * portal traversal and all End Gateway warping.
 */
@Mixin({ NetherPortalBlock.class, EndPortalBlock.class, EndGatewayBlock.class })
public abstract class VanillaPortalGuardMixin {
    @Unique
    private static final String NETHER_DIM = "minecraft:the_nether";

    @Unique
    private static final String END_DIM = "minecraft:the_end";

    @Unique
    private static final long MSG_COOLDOWN_MS = 2_000L;

    @Unique
    private static final Map<UUID, Long> CURVYMAGIC$LAST_PORTAL_MSG_MS = new ConcurrentHashMap<>();

    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void curvymagic$blockVanillaPortalTraversal(
        BlockState state,
        Level level,
        BlockPos pos,
        Entity entity,
        CallbackInfo ci
    ) {
        if (!(level instanceof ServerLevel serverLevel) || entity == null) {
            return;
        }

        Object self = this;
        if (self instanceof EndGatewayBlock) {
            curvymagic$notifyPortalBlocked(entity, DimensionGateGuard.MSG_WARP_BLOCKED);
            ci.cancel();
            return;
        }

        String currentDim = serverLevel.dimension().location().toString();
        String targetDim;
        String denyMsg;
        if (self instanceof NetherPortalBlock) {
            targetDim = NETHER_DIM.equals(currentDim) ? AscensionConstants.OVERWORLD_DIMENSION : NETHER_DIM;
            denyMsg = DimensionGateGuard.MSG_NETHER_PORTAL_BLOCKED;
        } else if (self instanceof EndPortalBlock) {
            targetDim = END_DIM.equals(currentDim) ? AscensionConstants.OVERWORLD_DIMENSION : END_DIM;
            denyMsg = DimensionGateGuard.MSG_END_PORTAL_BLOCKED;
        } else {
            return;
        }

        if (curvymagic$hasAuthorizedTicketInTree(entity, targetDim)) {
            return;
        }

        curvymagic$notifyPortalBlocked(entity, denyMsg);
        ci.cancel();
    }

    @Unique
    private static boolean curvymagic$hasAuthorizedTicketInTree(Entity entity, String targetDim) {
        Entity root = entity.getRootVehicle();
        Deque<Entity> queue = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        queue.add(root);
        visited.add(root.getUUID());
        if (visited.add(entity.getUUID())) {
            queue.add(entity);
        }
        while (!queue.isEmpty()) {
            Entity cur = queue.poll();
            if (AscensionFlightService.hasAuthorizedTransferTicket(cur.getUUID(), targetDim)) {
                return true;
            }
            for (Entity passenger : cur.getPassengers()) {
                if (passenger != null && visited.add(passenger.getUUID())) {
                    queue.add(passenger);
                }
            }
        }
        return false;
    }

    @Unique
    private static void curvymagic$notifyPortalBlocked(Entity entity, String message) {
        if (entity instanceof ServerPlayer player) {
            curvymagic$sendThrottled(player, message);
        }
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof ServerPlayer sp) {
                curvymagic$sendThrottled(sp, message);
            }
        }
    }

    @Unique
    private static void curvymagic$sendThrottled(ServerPlayer player, String message) {
        long now = System.currentTimeMillis();
        UUID uuid = player.getUUID();
        Long prev = CURVYMAGIC$LAST_PORTAL_MSG_MS.get(uuid);
        if (prev != null && (now - prev) < MSG_COOLDOWN_MS) {
            return;
        }
        CURVYMAGIC$LAST_PORTAL_MSG_MS.put(uuid, now);
        player.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.RED), true);
    }
}
