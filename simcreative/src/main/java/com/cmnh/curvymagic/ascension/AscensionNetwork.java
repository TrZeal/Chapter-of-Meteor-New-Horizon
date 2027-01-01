package com.cmnh.curvymagic.ascension;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Network payloads and thread-safe client rift cache for the Dimensional Ascension Station.
 */
public final class AscensionNetwork {
    public static final double MAX_ACTION_DISTANCE_SQR = 100.0;
    private static final int MAX_TARGET_DIM_LENGTH = 256;

    public static final byte ACTION_CYCLE_TARGET = 0;
    public static final byte ACTION_TOGGLE_ORBIT = 1;
    public static final byte ACTION_TOGGLE_STATION_BUILD = 2;
    public static final byte ACTION_START_ALTAR_CRAFT = 3;
    public static final byte ACTION_CANCEL_OR_CLOSE = 4;
    public static final byte ACTION_CLAIM_PENDING = 5;

    // 11.3 R7 Rift instability levels
    public static final byte INSTABILITY_NORMAL = 0;
    public static final byte INSTABILITY_WARNING = 1;
    public static final byte INSTABILITY_CRITICAL = 2;
    public static final byte INSTABILITY_COLLAPSING = 3;

    // 11.3 R7 Rocket magic field shield render states
    public static final byte SHIELD_STATE_OFF = 0;
    public static final byte SHIELD_STATE_IGNITED = 1;
    public static final byte SHIELD_STATE_PASSING_NORMAL = 2;
    public static final byte SHIELD_STATE_UNDERTIER_OVERLOAD = 3;
    public static final byte SHIELD_STATE_SHATTERED = 4;

    /**
     * Timestamped, dimension-scoped client rift cache entry preventing cross-dimension ghost rifts.
     */
    public record ClientRiftEntry(
        RiftSyncPayload payload,
        String dimensionId,
        long receivedGameTime
    ) {
        public ClientRiftEntry {
            payload = Objects.requireNonNull(payload, "payload");
            dimensionId = (dimensionId == null || dimensionId.isBlank())
                ? AscensionConstants.OVERWORLD_DIMENSION
                : dimensionId;
        }
    }

    /**
     * Client-side active rift cache keyed by immutable controller position (backward-compatible view).
     */
    public static final ConcurrentHashMap<BlockPos, RiftSyncPayload> CLIENT_RIFTS = new ConcurrentHashMap<>();

    /**
     * Client-side timestamped and dimension-tagged active rift cache.
     */
    public static final ConcurrentHashMap<BlockPos, ClientRiftEntry> CLIENT_RIFT_ENTRIES = new ConcurrentHashMap<>();

    /**
     * Client-side timestamped rocket magic field shield render state keyed by rocket entity ID.
     */
    public record ClientRocketShieldState(
        RocketShieldSyncPayload payload,
        String dimensionId,
        long receivedGameTime
    ) {
        public ClientRocketShieldState {
            payload = Objects.requireNonNull(payload, "payload");
            dimensionId = (dimensionId == null || dimensionId.isBlank())
                ? AscensionConstants.OVERWORLD_DIMENSION
                : dimensionId;
        }
    }

    public static final ConcurrentHashMap<Integer, ClientRocketShieldState> CLIENT_ROCKET_SHIELDS = new ConcurrentHashMap<>();

    /**
     * Decoupled server action callback registered by the station service.
     */
    @FunctionalInterface
    public interface StationActionHandler {
        void handle(ServerPlayer player, StationActionPayload payload);
    }

    public static volatile StationActionHandler actionHandler;

    /**
     * Decoupled server callback for C2S under-tier launch key release synchronization (backward-compatible).
     */
    @Nullable
    public static volatile Consumer<ServerPlayer> underTierReleaseHandler;

    /**
     * P1-5: Preferred server callback receiving both player and exact client-reported rocket entity ID.
     */
    @Nullable
    public static volatile BiConsumer<ServerPlayer, Integer> underTierReleaseEntityHandler;

    private AscensionNetwork() {}

    /**
     * S2C rift synchronization payload carrying frozen render uniforms, eye presence flag,
     * 11.3 R7 closing start fractions, maintenance buffer/instability telemetry, and anchor positions.
     */
    public record RiftSyncPayload(
        BlockPos ctrlPos,
        BlockPos originPos,
        byte facingOrdinal,
        boolean active,
        boolean hasEye,
        int routeIndex,
        byte stageOrdinal,
        byte phaseOrdinal,
        long serverStartTick,
        long seed,
        float chargeRatio,
        float closeStartLengthFrac,
        float closeStartOpenFrac,
        float bufferSeconds,
        byte instabilityLevel,
        boolean eyeMissing
    ) implements CustomPacketPayload {
        public static final Type<RiftSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "ascension_rift_sync")
        );

        public static final StreamCodec<FriendlyByteBuf, RiftSyncPayload> STREAM_CODEC = StreamCodec.of(
            RiftSyncPayload::encode,
            RiftSyncPayload::decode
        );

        /** Backward-compatible 11-arg constructor defaulting 11.3 R7 fields. */
        public RiftSyncPayload(
            BlockPos ctrlPos,
            BlockPos originPos,
            byte facingOrdinal,
            boolean active,
            boolean hasEye,
            int routeIndex,
            byte stageOrdinal,
            byte phaseOrdinal,
            long serverStartTick,
            long seed,
            float chargeRatio
        ) {
            this(
                ctrlPos,
                originPos,
                facingOrdinal,
                active,
                hasEye,
                routeIndex,
                stageOrdinal,
                phaseOrdinal,
                serverStartTick,
                seed,
                chargeRatio,
                1.0f,
                1.0f,
                20.0f,
                INSTABILITY_NORMAL,
                false
            );
        }

        /** Backward-compatible 10-arg constructor defaulting {@code hasEye = active && routeIndex >= 0}. */
        public RiftSyncPayload(
            BlockPos ctrlPos,
            BlockPos originPos,
            byte facingOrdinal,
            boolean active,
            int routeIndex,
            byte stageOrdinal,
            byte phaseOrdinal,
            long serverStartTick,
            long seed,
            float chargeRatio
        ) {
            this(
                ctrlPos,
                originPos,
                facingOrdinal,
                active,
                active && routeIndex >= 0,
                routeIndex,
                stageOrdinal,
                phaseOrdinal,
                serverStartTick,
                seed,
                chargeRatio,
                1.0f,
                1.0f,
                20.0f,
                INSTABILITY_NORMAL,
                false
            );
        }

        public RiftSyncPayload {
            ctrlPos = Objects.requireNonNull(ctrlPos, "ctrlPos").immutable();
            originPos = Objects.requireNonNull(originPos, "originPos").immutable();
        }

        private static void encode(FriendlyByteBuf buf, RiftSyncPayload payload) {
            buf.writeBlockPos(payload.ctrlPos());
            buf.writeBlockPos(payload.originPos());
            buf.writeByte(payload.facingOrdinal());
            buf.writeBoolean(payload.active());
            buf.writeBoolean(payload.hasEye());
            buf.writeVarInt(payload.routeIndex());
            buf.writeByte(payload.stageOrdinal());
            buf.writeByte(payload.phaseOrdinal());
            buf.writeLong(payload.serverStartTick());
            buf.writeLong(payload.seed());
            buf.writeFloat(payload.chargeRatio());
            buf.writeFloat(payload.closeStartLengthFrac());
            buf.writeFloat(payload.closeStartOpenFrac());
            buf.writeFloat(payload.bufferSeconds());
            buf.writeByte(payload.instabilityLevel());
            buf.writeBoolean(payload.eyeMissing());
        }

        private static RiftSyncPayload decode(FriendlyByteBuf buf) {
            BlockPos ctrlPos = buf.readBlockPos();
            BlockPos originPos = buf.readBlockPos();
            byte facingOrdinal = buf.readByte();
            boolean active = buf.readBoolean();
            boolean hasEye = buf.readBoolean();
            int routeIndex = buf.readVarInt();
            byte stageOrdinal = buf.readByte();
            byte phaseOrdinal = buf.readByte();
            long serverStartTick = buf.readLong();
            long seed = buf.readLong();
            float chargeRatio = buf.readFloat();
            float closeStartLengthFrac = buf.readFloat();
            float closeStartOpenFrac = buf.readFloat();
            float bufferSeconds = buf.readFloat();
            byte instabilityLevel = buf.readByte();
            boolean eyeMissing = buf.readBoolean();
            return new RiftSyncPayload(
                ctrlPos,
                originPos,
                facingOrdinal,
                active,
                hasEye,
                routeIndex,
                stageOrdinal,
                phaseOrdinal,
                serverStartTick,
                seed,
                chargeRatio,
                closeStartLengthFrac,
                closeStartOpenFrac,
                bufferSeconds,
                instabilityLevel,
                eyeMissing
            );
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * 11.3 R7 S2C payload synchronizing active rocket magic field shield render state to nearby clients.
     */
    public record RocketShieldSyncPayload(
        int rocketEntityId,
        int rocketTier,
        byte shieldState,
        long serverStartTick,
        BlockPos originPos,
        byte facingOrdinal
    ) implements CustomPacketPayload {
        public static final Type<RocketShieldSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "ascension_rocket_shield_sync")
        );

        public static final StreamCodec<FriendlyByteBuf, RocketShieldSyncPayload> STREAM_CODEC = StreamCodec.of(
            RocketShieldSyncPayload::encode,
            RocketShieldSyncPayload::decode
        );

        public RocketShieldSyncPayload {
            originPos = originPos == null ? BlockPos.ZERO : originPos.immutable();
        }

        private static void encode(FriendlyByteBuf buf, RocketShieldSyncPayload payload) {
            buf.writeVarInt(payload.rocketEntityId());
            buf.writeVarInt(payload.rocketTier());
            buf.writeByte(payload.shieldState());
            buf.writeLong(payload.serverStartTick());
            buf.writeBlockPos(payload.originPos());
            buf.writeByte(payload.facingOrdinal());
        }

        private static RocketShieldSyncPayload decode(FriendlyByteBuf buf) {
            int rocketEntityId = buf.readVarInt();
            int rocketTier = buf.readVarInt();
            byte shieldState = buf.readByte();
            long serverStartTick = buf.readLong();
            BlockPos originPos = buf.readBlockPos();
            byte facingOrdinal = buf.readByte();
            return new RocketShieldSyncPayload(
                rocketEntityId,
                rocketTier,
                shieldState,
                serverStartTick,
                originPos,
                facingOrdinal
            );
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * C2S station control action payload.
     */
    public record StationActionPayload(
        BlockPos ctrlPos,
        byte actionType,
        @Nullable String targetDimId
    ) implements CustomPacketPayload {
        public static final Type<StationActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "ascension_station_action")
        );

        public static final StreamCodec<FriendlyByteBuf, StationActionPayload> STREAM_CODEC = StreamCodec.of(
            StationActionPayload::encode,
            StationActionPayload::decode
        );

        public StationActionPayload {
            ctrlPos = Objects.requireNonNull(ctrlPos, "ctrlPos").immutable();
        }

        private static void encode(FriendlyByteBuf buf, StationActionPayload payload) {
            buf.writeBlockPos(payload.ctrlPos());
            buf.writeByte(payload.actionType());
            String dimId = payload.targetDimId();
            if (dimId == null) {
                buf.writeBoolean(false);
            } else {
                buf.writeBoolean(true);
                buf.writeUtf(dimId, MAX_TARGET_DIM_LENGTH);
            }
        }

        private static StationActionPayload decode(FriendlyByteBuf buf) {
            BlockPos ctrlPos = buf.readBlockPos();
            byte actionType = buf.readByte();
            String targetDimId = buf.readBoolean() ? buf.readUtf(MAX_TARGET_DIM_LENGTH) : null;
            return new StationActionPayload(ctrlPos, actionType, targetDimId);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * C2S payload sent when the client releases the launch key after an under-tier rocket warning.
     */
    public record UnderTierReleasePayload(
        int rocketEntityId
    ) implements CustomPacketPayload {
        public static final Type<UnderTierReleasePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "ascension_under_tier_release")
        );

        public static final StreamCodec<FriendlyByteBuf, UnderTierReleasePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.rocketEntityId()),
            buf -> new UnderTierReleasePayload(buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * S2C payload informing the client that a rocket ignition attempt was denied by the server,
     * clearing any local launch countdown or launching state on the client entity.
     */
    public record RocketLaunchDeniedPayload(
        int rocketEntityId
    ) implements CustomPacketPayload {
        public static final Type<RocketLaunchDeniedPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AscensionConstants.NAMESPACE, "ascension_launch_denied")
        );

        public static final StreamCodec<FriendlyByteBuf, RocketLaunchDeniedPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.rocketEntityId()),
            buf -> new RocketLaunchDeniedPayload(buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void registerPayloads(PayloadRegistrar registrar) {
        registrar.playToClient(
            RiftSyncPayload.TYPE,
            RiftSyncPayload.STREAM_CODEC,
            AscensionNetwork::handleRiftSync
        );
        registrar.playToServer(
            StationActionPayload.TYPE,
            StationActionPayload.STREAM_CODEC,
            AscensionNetwork::handleStationAction
        );
        registrar.playToServer(
            UnderTierReleasePayload.TYPE,
            UnderTierReleasePayload.STREAM_CODEC,
            AscensionNetwork::handleUnderTierRelease
        );
        registrar.playToClient(
            RocketLaunchDeniedPayload.TYPE,
            RocketLaunchDeniedPayload.STREAM_CODEC,
            AscensionNetwork::handleRocketLaunchDenied
        );
        registrar.playToClient(
            RocketShieldSyncPayload.TYPE,
            RocketShieldSyncPayload.STREAM_CODEC,
            AscensionNetwork::handleRocketShieldSync
        );
    }

    public static void clearClientCache() {
        CLIENT_RIFTS.clear();
        CLIENT_RIFT_ENTRIES.clear();
        CLIENT_ROCKET_SHIELDS.clear();
    }

    public static void clearClientRocketShields() {
        CLIENT_ROCKET_SHIELDS.clear();
    }

    public static Map<Integer, ClientRocketShieldState> getClientRocketShields() {
        return Collections.unmodifiableMap(CLIENT_ROCKET_SHIELDS);
    }

    public static void applyClientRocketShieldSync(
        @Nullable RocketShieldSyncPayload payload,
        @Nullable String dimensionId,
        long receivedGameTime
    ) {
        if (payload == null) {
            return;
        }
        String dim = (dimensionId == null || dimensionId.isBlank())
            ? AscensionConstants.OVERWORLD_DIMENSION
            : dimensionId;
        if (payload.shieldState() == SHIELD_STATE_OFF) {
            CLIENT_ROCKET_SHIELDS.remove(payload.rocketEntityId());
        } else {
            ClientRocketShieldState existing = CLIENT_ROCKET_SHIELDS.get(payload.rocketEntityId());
            RocketShieldSyncPayload effective = payload;
            if (existing != null
                && dim.equals(existing.dimensionId())
                && existing.payload().shieldState() == payload.shieldState()) {
                effective = new RocketShieldSyncPayload(
                    payload.rocketEntityId(),
                    payload.rocketTier(),
                    payload.shieldState(),
                    existing.payload().serverStartTick(),
                    payload.originPos(),
                    payload.facingOrdinal()
                );
            }
            CLIENT_ROCKET_SHIELDS.put(
                payload.rocketEntityId(),
                new ClientRocketShieldState(effective, dim, receivedGameTime)
            );
        }
    }

    public static void pruneExpiredOrOtherDimRocketShields(
        @Nullable String currentDimId,
        long currentGameTime,
        long maxAgeTicks
    ) {
        if (currentDimId == null || currentDimId.isBlank()) {
            CLIENT_ROCKET_SHIELDS.clear();
            return;
        }
        CLIENT_ROCKET_SHIELDS.entrySet().removeIf(e -> {
            ClientRocketShieldState entry = e.getValue();
            if (entry == null || !currentDimId.equals(entry.dimensionId())) {
                return true;
            }
            if (currentGameTime < entry.receivedGameTime()) {
                return true;
            }
            return maxAgeTicks >= 0L && (currentGameTime - entry.receivedGameTime()) > maxAgeTicks;
        });
    }

    public static void applyClientRiftSync(RiftSyncPayload payload) {
        applyClientRiftSync(payload, AscensionConstants.OVERWORLD_DIMENSION, 0L);
    }

    public static void applyClientRiftSync(
        @Nullable RiftSyncPayload payload,
        @Nullable String dimensionId,
        long receivedGameTime
    ) {
        if (payload == null) {
            return;
        }
        String dim = (dimensionId == null || dimensionId.isBlank())
            ? AscensionConstants.OVERWORLD_DIMENSION
            : dimensionId;
        if (payload.active() && AscensionConstants.OVERWORLD_DIMENSION.equals(dim)) {
            CLIENT_RIFTS.put(payload.ctrlPos(), payload);
            CLIENT_RIFT_ENTRIES.put(payload.ctrlPos(), new ClientRiftEntry(payload, dim, receivedGameTime));
        } else {
            CLIENT_RIFTS.remove(payload.ctrlPos());
            CLIENT_RIFT_ENTRIES.remove(payload.ctrlPos());
        }
    }

    /**
     * Prunes stale or non-Overworld client rift cache entries.
     * Immediately clears the entire cache when the client is not in {@code minecraft:overworld}.
     */
    public static void pruneExpiredOrOtherDimRifts(
        @Nullable String currentDimId,
        long currentGameTime,
        long maxAgeTicks
    ) {
        if (!AscensionConstants.OVERWORLD_DIMENSION.equals(currentDimId)) {
            clearClientCache();
            return;
        }
        CLIENT_RIFT_ENTRIES.entrySet().removeIf(e -> {
            ClientRiftEntry entry = e.getValue();
            if (entry == null || !AscensionConstants.OVERWORLD_DIMENSION.equals(entry.dimensionId())) {
                return true;
            }
            if (currentGameTime < entry.receivedGameTime()) {
                return true;
            }
            return maxAgeTicks >= 0L && (currentGameTime - entry.receivedGameTime()) > maxAgeTicks;
        });
        CLIENT_RIFTS.keySet().removeIf(pos -> !CLIENT_RIFT_ENTRIES.containsKey(pos));
    }

    public static void sendRiftSync(ServerLevel level, RiftSyncPayload payload, double range) {
        if (level == null || payload == null || range <= 0.0) {
            return;
        }
        double rangeSqr = range * range;
        Vec3 ctrlCenter = Vec3.atCenterOf(payload.ctrlPos());
        Vec3 originCenter = Vec3.atCenterOf(payload.originPos());
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(ctrlCenter) <= rangeSqr || player.distanceToSqr(originCenter) <= rangeSqr) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    public static void sendStationAction(BlockPos ctrlPos, byte actionType, @Nullable String targetDimId) {
        PacketDistributor.sendToServer(new StationActionPayload(ctrlPos, actionType, targetDimId));
    }

    public static void sendUnderTierRelease(int rocketEntityId) {
        PacketDistributor.sendToServer(new UnderTierReleasePayload(rocketEntityId));
    }

    public static void sendRocketLaunchDenied(@Nullable ServerPlayer player, int rocketEntityId) {
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new RocketLaunchDeniedPayload(rocketEntityId));
        }
    }

    public static void sendRocketShieldSync(
        @Nullable ServerLevel level,
        @Nullable RocketShieldSyncPayload payload,
        double range
    ) {
        if (level == null || payload == null || range <= 0.0) {
            return;
        }
        double rangeSqr = range * range;
        Vec3 originCenter = Vec3.atCenterOf(payload.originPos());
        Entity rocket = level.getEntity(payload.rocketEntityId());
        Vec3 rocketPos = rocket != null ? rocket.position() : originCenter;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(rocketPos) <= rangeSqr || player.distanceToSqr(originCenter) <= rangeSqr) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    private static void handleRocketShieldSync(RocketShieldSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            String dimId = AscensionConstants.OVERWORLD_DIMENSION;
            long gameTime = 0L;
            if (ctx.player() != null && ctx.player().level() != null) {
                dimId = ctx.player().level().dimension().location().toString();
                gameTime = ctx.player().level().getGameTime();
            }
            applyClientRocketShieldSync(payload, dimId, gameTime);
        });
    }

    private static void handleRiftSync(RiftSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            String dimId = AscensionConstants.OVERWORLD_DIMENSION;
            long gameTime = 0L;
            if (ctx.player() != null && ctx.player().level() != null) {
                dimId = ctx.player().level().dimension().location().toString();
                gameTime = ctx.player().level().getGameTime();
            }
            applyClientRiftSync(payload, dimId, gameTime);
        });
    }

    private static void handleStationAction(StationActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.isAlive() || player.isRemoved()) {
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(payload.ctrlPos())) > MAX_ACTION_DISTANCE_SQR) {
                return;
            }
            StationActionHandler handler = actionHandler;
            if (handler != null) {
                handler.handle(player, payload);
            }
        });
    }

    private static void handleUnderTierRelease(UnderTierReleasePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.isAlive() || player.isRemoved()) {
                return;
            }
            BiConsumer<ServerPlayer, Integer> entityHandler = underTierReleaseEntityHandler;
            if (entityHandler != null) {
                entityHandler.accept(player, payload.rocketEntityId());
                return;
            }
            Consumer<ServerPlayer> handler = underTierReleaseHandler;
            if (handler != null) {
                handler.accept(player);
            }
        });
    }

    private static void handleRocketLaunchDenied(RocketLaunchDeniedPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> applyClientRocketLaunchDenied(payload.rocketEntityId()));
    }

    private static void applyClientRocketLaunchDenied(int rocketEntityId) {
        try {
            Class<?> mcCls = Class.forName("net.minecraft.client.Minecraft");
            Object mc = mcCls.getMethod("getInstance").invoke(null);
            if (mc == null) return;
            Field levelField = mcCls.getField("level");
            Object clientLevel = levelField.get(mc);
            if (clientLevel == null) return;
            Method getEntity = clientLevel.getClass().getMethod("getEntity", int.class);
            Object entity = getEntity.invoke(clientLevel, rocketEntityId);
            if (entity != null) {
                clearRocketLaunchStateReflective(entity);
            }
        } catch (Throwable ignored) {
            // Safe no-op on dedicated server or if client classes are absent
        }
    }

    /**
     * Clears Ad Astra rocket launch countdown / launching flags via safe reflection
     * on either client or server entity instances.
     */
    @SuppressWarnings("unchecked")
    public static void clearRocketLaunchStateReflective(@Nullable Object rocket) {
        if (rocket == null) return;
        Class<?> cls = rocket.getClass();

        for (String methodName : new String[]{"setLaunching", "setHasLaunched", "setFlying"}) {
            try {
                Method m = cls.getMethod(methodName, boolean.class);
                m.invoke(rocket, false);
            } catch (Throwable ignored) {
                // optional
            }
        }
        for (String methodName : new String[]{"setLaunchTicks"}) {
            try {
                Method m = cls.getMethod(methodName, int.class);
                m.invoke(rocket, -1);
            } catch (Throwable ignored) {
                // optional
            }
        }

        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            for (Field f : cur.getDeclaredFields()) {
                String name = f.getName();
                try {
                    f.setAccessible(true);
                    if (f.getType() == boolean.class
                        && ("isLaunching".equals(name) || "launching".equals(name) || "hasLaunched".equals(name) || "isFlying".equals(name))) {
                        f.setBoolean(rocket, false);
                    } else if (f.getType() == int.class && "launchTicks".equals(name)) {
                        f.setInt(rocket, -1);
                    } else if (rocket instanceof Entity entity
                        && EntityDataAccessor.class.isAssignableFrom(f.getType())) {
                        Object acc = f.get(null);
                        if (acc instanceof EntityDataAccessor<?> accessor) {
                            if ("IS_LAUNCHING".equals(name) || "LAUNCHING".equals(name) || "HAS_LAUNCHED".equals(name)) {
                                entity.getEntityData().set((EntityDataAccessor<Boolean>) accessor, false);
                            } else if ("LAUNCH_TICKS".equals(name)) {
                                entity.getEntityData().set((EntityDataAccessor<Integer>) accessor, -1);
                            }
                        }
                    }
                } catch (Throwable ignored) {
                    // skip inaccessible or type-mismatched field
                }
            }
            cur = cur.getSuperclass();
        }
    }
}
