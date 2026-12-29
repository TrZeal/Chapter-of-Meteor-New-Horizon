package com.cmnh.curvymagic.jade;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;

/**
 * Lightweight KubeJS-to-Jade bridge so KubeJS server scripts can natively define
 * Jade text lines and solid-color native progress bars with hot {@code /reload}
 * support (no Java recompilation or custom inner cards needed).
 */
public final class KjsJadeBridge {
    public static final String TAG_ENTRIES = "cmnh_kjs_jade";
    public static final String TYPE_TEXT = "text";
    public static final String TYPE_BAR = "bar";

    @FunctionalInterface
    public interface BlockJadeCallback {
        void accept(BlockAccessor accessor, Builder builder);
    }

    public static final class Builder {
        private final ListTag entries = new ListTag();

        public Builder text(String legacyFormattedText) {
            if (legacyFormattedText == null) return this;
            CompoundTag e = new CompoundTag();
            e.putString("t", TYPE_TEXT);
            e.putString("s", legacyFormattedText);
            entries.add(e);
            return this;
        }

        public Builder bar(double ratio, long argbColor, String legacyFormattedText) {
            CompoundTag e = new CompoundTag();
            e.putString("t", TYPE_BAR);
            float clamped = (float) Math.max(0.0, Math.min(1.0, Double.isFinite(ratio) ? ratio : 0.0));
            e.putFloat("r", clamped);
            e.putInt("c", (int) argbColor);
            e.putString("s", legacyFormattedText == null ? "" : legacyFormattedText);
            entries.add(e);
            return this;
        }

        public boolean isEmpty() {
            return entries.isEmpty();
        }

        public ListTag toListTag() {
            return entries;
        }
    }

    private static final ConcurrentHashMap<ResourceLocation, BlockJadeCallback> CALLBACKS = new ConcurrentHashMap<>();

    private KjsJadeBridge() {}

    public static void clear() {
        CALLBACKS.clear();
    }

    public static void registerBlock(String blockId, BlockJadeCallback callback) {
        if (blockId == null || blockId.isBlank() || callback == null) return;
        CALLBACKS.put(ResourceLocation.parse(blockId), callback);
    }

    public static boolean hasCallback(ResourceLocation blockId) {
        return blockId != null && CALLBACKS.containsKey(blockId);
    }

    public static void populate(ResourceLocation blockId, BlockAccessor accessor, CompoundTag data) {
        if (blockId == null || accessor == null || data == null) return;
        BlockJadeCallback cb = CALLBACKS.get(blockId);
        if (cb == null) return;
        Builder builder = new Builder();
        try {
            cb.accept(accessor, builder);
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("KjsJadeBridge callback error for {}", blockId, t);
            return;
        }
        if (!builder.isEmpty()) {
            data.put(TAG_ENTRIES, builder.toListTag());
        }
    }
}
