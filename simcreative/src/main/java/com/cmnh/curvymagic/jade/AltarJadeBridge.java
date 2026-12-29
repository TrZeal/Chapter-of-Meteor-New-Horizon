package com.cmnh.curvymagic.jade;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Lightweight server-side state cache updated by CMNH's MBD2 altar KubeJS
 * script so {@link AltarJadePlugin} can stream exact formed state, Source,
 * Mana, ritual progress, and readiness hints to Jade without needing any GUI.
 */
public final class AltarJadeBridge {
    public static final int STATUS_UNFORMED = 0;
    public static final int STATUS_NO_CENTER = 1;
    public static final int STATUS_NO_RECIPE = 2;
    public static final int STATUS_LOW_ESSENCE = 3;
    public static final int STATUS_LOW_ENERGY = 4;
    public static final int STATUS_READY = 5;
    public static final int STATUS_WORKING = 6;

    public record Snapshot(
        boolean awakening,
        boolean formed,
        int sourceCur,
        int sourceMax,
        int sourceReq,
        int manaCur,
        int manaMax,
        int manaReq,
        int progress,
        int duration,
        int statusCode,
        long gameTime
    ) {}

    private static final ConcurrentHashMap<String, Snapshot> SNAPSHOTS = new ConcurrentHashMap<>();

    private AltarJadeBridge() {}

    public static String key(Level level, BlockPos pos) {
        return level.dimension().location() + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public static void updateStatus(
        Level level,
        BlockPos pos,
        boolean awakening,
        boolean formed,
        int sourceCur,
        int sourceMax,
        int sourceReq,
        int manaCur,
        int manaMax,
        int manaReq,
        int progress,
        int duration,
        int statusCode
    ) {
        if (level == null || pos == null) return;
        SNAPSHOTS.put(
            key(level, pos),
            new Snapshot(
                awakening,
                formed,
                Math.max(0, sourceCur),
                Math.max(0, sourceMax),
                Math.max(1, sourceReq),
                Math.max(0, manaCur),
                Math.max(0, manaMax),
                Math.max(1, manaReq),
                Math.max(0, progress),
                Math.max(1, duration),
                statusCode,
                level.getGameTime()
            )
        );
    }

    public static void clearStatus(Level level, BlockPos pos) {
        if (level == null || pos == null) return;
        SNAPSHOTS.remove(key(level, pos));
    }

    public static Snapshot getStatus(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        return SNAPSHOTS.get(key(level, pos));
    }
}
