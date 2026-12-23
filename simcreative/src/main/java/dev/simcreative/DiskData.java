package dev.simcreative;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** NBT helpers. All data lives in the vanilla custom_data component so no custom component is needed. */
public final class DiskData {
    public static final int[] GENERAL_CAPACITY = {2, 4, 8, 16, 32};
    public static final List<String> ABILITY_IDS = List.of(
            "flight", "invulnerable", "satiety",
            "instant_mine", "armament", "purity", "revival", "insight", "voidstep");

    private DiskData() { }

    private static CompoundTag read(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    private static void write(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static List<String> entries(ItemStack stack) {
        List<String> out = new ArrayList<>();
        CompoundTag tag = read(stack);
        ListTag list = tag.getList("entries", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) out.add(list.getString(i));
        return out;
    }

    public static void setEntries(ItemStack stack, List<String> entries) {
        CompoundTag tag = read(stack);
        ListTag list = new ListTag();
        for (String e : entries) list.add(StringTag.valueOf(e));
        tag.put("entries", list);
        write(stack, tag);
    }

    /** True when the stack is a unit that already carries or has started collecting data. */
    public static boolean hasData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CompoundTag tag = read(stack);
        if (!tag.getList("entries", Tag.TAG_STRING).isEmpty()) return true;
        if (!tag.getList("learned", Tag.TAG_STRING).isEmpty()) return true;
        return !tag.getCompound("learning").isEmpty();
    }

    /** Adds an item ID to the activated entries; returns false when it is already active. */
    public static boolean addEntry(ItemStack stack, String id) {
        List<String> entries = entries(stack);
        if (entries.contains(id)) return false;
        entries.add(id);
        setEntries(stack, entries);
        return true;
    }

    /** Item IDs that finished the learning phase but have not been activated yet. */
    public static List<String> learned(ItemStack stack) {
        List<String> out = new ArrayList<>();
        CompoundTag tag = read(stack);
        ListTag list = tag.getList("learned", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) out.add(list.getString(i));
        return out;
    }

    public static void setLearned(ItemStack stack, List<String> learned) {
        CompoundTag tag = read(stack);
        ListTag list = new ListTag();
        for (String e : learned) list.add(StringTag.valueOf(e));
        tag.put("learned", list);
        write(stack, tag);
    }

    public static void addLearned(ItemStack stack, String id) {
        List<String> learned = learned(stack);
        if (learned.contains(id)) return;
        learned.add(id);
        setLearned(stack, learned);
    }

    public static void removeLearned(ItemStack stack, String id) {
        List<String> learned = learned(stack);
        if (learned.remove(id)) setLearned(stack, learned);
    }

    /** How many items of a given ID have been consumed during the initial learning phase. */
    public static int learningProgress(ItemStack stack, String id) {
        return read(stack).getCompound("learning").getInt(id);
    }

    public static void setLearningProgress(ItemStack stack, String id, int progress) {
        CompoundTag tag = read(stack);
        CompoundTag learning = tag.getCompound("learning");
        if (progress <= 0) learning.remove(id);
        else learning.putInt(id, progress);
        if (learning.isEmpty()) tag.remove("learning");
        else tag.put("learning", learning);
        write(stack, tag);
    }

    /** All in-progress learning counts on a unit, in save order. */
    public static Map<String, Integer> learning(ItemStack stack) {
        Map<String, Integer> out = new LinkedHashMap<>();
        CompoundTag learning = read(stack).getCompound("learning");
        for (String id : learning.getAllKeys()) {
            int progress = learning.getInt(id);
            if (progress > 0) out.put(id, progress);
        }
        return out;
    }

    public record BoundPlayer(UUID uuid, String name) { }

    /** All players bound to this card. One card can bind several players. */
    public static List<BoundPlayer> boundPlayers(ItemStack stack) {
        List<BoundPlayer> out = new ArrayList<>();
        CompoundTag tag = read(stack);
        ListTag list = tag.getList("bound_players", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            UUID uuid = parseUuid(c.getString("uuid"));
            if (uuid == null || out.stream().anyMatch(p -> p.uuid().equals(uuid))) continue;
            out.add(new BoundPlayer(uuid, c.getString("name")));
        }
        // Read the old single-player layout so existing cards survive this update.
        if (out.isEmpty()) {
            UUID legacy = parseUuid(tag.getString("bound_uuid"));
            if (legacy != null) out.add(new BoundPlayer(legacy, tag.getString("bound_name")));
        }
        return out;
    }

    public static boolean isBound(ItemStack stack, UUID uuid) {
        return uuid != null && boundPlayers(stack).stream().anyMatch(p -> p.uuid().equals(uuid));
    }

    public static List<UUID> boundUuids(ItemStack stack) {
        return boundPlayers(stack).stream().map(BoundPlayer::uuid).toList();
    }

    /** Adds another player to the card. Returns false when that player is already bound. */
    public static boolean addBinding(ItemStack stack, String name, UUID uuid) {
        if (uuid == null) return false;
        List<BoundPlayer> players = boundPlayers(stack);
        if (players.stream().anyMatch(p -> p.uuid().equals(uuid))) return false;
        players.add(new BoundPlayer(uuid, name == null ? "" : name));
        CompoundTag tag = read(stack);
        ListTag list = new ListTag();
        for (BoundPlayer p : players) {
            CompoundTag c = new CompoundTag();
            c.putString("uuid", p.uuid().toString());
            c.putString("name", p.name());
            list.add(c);
        }
        tag.put("bound_players", list);
        tag.remove("bound_name");
        tag.remove("bound_uuid");
        write(stack, tag);
        return true;
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try { return UUID.fromString(raw); } catch (RuntimeException e) { return null; }
    }

    public static String boundName(ItemStack stack) {
        List<BoundPlayer> players = boundPlayers(stack);
        return players.isEmpty() ? "" : players.get(0).name();
    }

    public static UUID boundUuid(ItemStack stack) {
        List<BoundPlayer> players = boundPlayers(stack);
        return players.isEmpty() ? null : players.get(0).uuid();
    }
}
