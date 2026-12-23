package dev.simcreative;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * First-layer activation trigger counters. Each pending attempt that does not
 * reach the final 30% / 70% roll increases the next attempt's chance by the
 * configured step, capped by the configured maximum. The counter is shared by
 * item ID across the server and persisted in the overworld's data storage.
 */
public final class PityData extends SavedData {
    /** Version 3: 0.01% start, +0.02 percentage points per miss, 5% cap. */
    public static final int SCHEMA = 3;
    private static final String DATA_NAME = "simcreative_pity";

    private final Map<String, Integer> attempts = new HashMap<>();

    private PityData() { }

    private static PityData load(CompoundTag tag, HolderLookup.Provider registries) {
        PityData data = new PityData();
        if (tag.getInt("schema") != SCHEMA) return data;
        CompoundTag counts = tag.getCompound("attempts");
        for (String id : counts.getAllKeys()) {
            int value = counts.getInt(id);
            if (value > 0) data.attempts.put(id, value);
        }
        return data;
    }

    public static PityData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(PityData::new, PityData::load), DATA_NAME);
    }

    public int attempts(String id) {
        return attempts.getOrDefault(id, 0);
    }

    public void setAttempts(String id, int value) {
        if (value <= 0) attempts.remove(id);
        else attempts.put(id, value);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schema", SCHEMA);
        CompoundTag counts = new CompoundTag();
        for (Map.Entry<String, Integer> entry : attempts.entrySet()) {
            counts.putInt(entry.getKey(), entry.getValue());
        }
        tag.put("attempts", counts);
        return tag;
    }
}
