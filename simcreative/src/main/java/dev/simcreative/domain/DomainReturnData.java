package dev.simcreative.domain;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent Overworld SavedData storing pre-domain return points and player capability snapshots.
 * Ensures players who disconnect or experience a server restart while inside an ephemeral domain
 * are always returned cleanly to their original coordinates, game mode, and flight/invulnerability state.
 */
public final class DomainReturnData extends SavedData {
    private static final String DATA_NAME = "simcreative_domain_returns";

    private final Map<UUID, DomainInstance.ReturnPoint> pendingReturns = new HashMap<>();

    public static DomainReturnData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(DomainReturnData::new, DomainReturnData::load),
                DATA_NAME);
    }

    public void put(UUID playerId, DomainInstance.ReturnPoint point) {
        if (playerId == null || point == null) return;
        pendingReturns.put(playerId, point);
        setDirty();
    }

    public DomainInstance.ReturnPoint getPoint(UUID playerId) {
        return playerId == null ? null : pendingReturns.get(playerId);
    }

    public DomainInstance.ReturnPoint remove(UUID playerId) {
        if (playerId == null) return null;
        DomainInstance.ReturnPoint removed = pendingReturns.remove(playerId);
        if (removed != null) setDirty();
        return removed;
    }

    private static DomainReturnData load(CompoundTag tag, HolderLookup.Provider registries) {
        DomainReturnData data = new DomainReturnData();
        ListTag list = tag.getList("Returns", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            if (!e.hasUUID("Player")) continue;
            UUID id = e.getUUID("Player");
            ResourceLocation dimLoc = ResourceLocation.tryParse(e.getString("Dim"));
            ResourceKey<Level> dim = dimLoc != null ? ResourceKey.create(Registries.DIMENSION, dimLoc) : Level.OVERWORLD;
            double x = e.getDouble("X");
            double y = e.getDouble("Y");
            double z = e.getDouble("Z");
            float yaw = e.getFloat("Yaw");
            float pitch = e.getFloat("Pitch");
            GameType gt = GameType.byName(e.getString("GameType"), GameType.SURVIVAL);
            boolean prevMayFly = e.getBoolean("PrevMayFly");
            boolean prevFlying = e.getBoolean("PrevFlying");
            boolean prevInvulnerable = e.getBoolean("PrevInvulnerable");
            data.pendingReturns.put(id, new DomainInstance.ReturnPoint(
                    dim, x, y, z, yaw, pitch, gt, prevMayFly, prevFlying, prevInvulnerable));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, DomainInstance.ReturnPoint> entry : pendingReturns.entrySet()) {
            DomainInstance.ReturnPoint pt = entry.getValue();
            if (pt == null) continue;
            CompoundTag e = new CompoundTag();
            e.putUUID("Player", entry.getKey());
            e.putString("Dim", pt.dimension().location().toString());
            e.putDouble("X", pt.x());
            e.putDouble("Y", pt.y());
            e.putDouble("Z", pt.z());
            e.putFloat("Yaw", pt.yaw());
            e.putFloat("Pitch", pt.pitch());
            e.putString("GameType", pt.previousGameType() != null ? pt.previousGameType().getName() : GameType.SURVIVAL.getName());
            e.putBoolean("PrevMayFly", pt.prevMayFly());
            e.putBoolean("PrevFlying", pt.prevFlying());
            e.putBoolean("PrevInvulnerable", pt.prevInvulnerable());
            list.add(e);
        }
        tag.put("Returns", list);
        return tag;
    }
}
