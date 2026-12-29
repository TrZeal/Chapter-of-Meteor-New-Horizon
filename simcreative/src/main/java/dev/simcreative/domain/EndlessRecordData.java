package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent server-wide SavedData for Endless Abyss highest floors, Top-10 leaderboard,
 * and first-clear milestone rewards (floors 5, 10, 15, 20, 30, 50).
 */
public final class EndlessRecordData extends SavedData {
    private static final String DATA_NAME = "simcreative_endless";
    public static final int[] MILESTONES = {5, 10, 15, 20, 30, 50};

    public record LeaderboardEntry(String playerName, int bestFloor) { }

    private static final class PlayerRecord {
        String name;
        int bestFloor;
        final Set<Integer> claimedMilestones = new HashSet<>();
    }

    private final Map<UUID, PlayerRecord> records = new HashMap<>();

    public static EndlessRecordData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(EndlessRecordData::new, EndlessRecordData::load, null),
                DATA_NAME);
    }

    public int bestFloor(UUID playerId) {
        PlayerRecord rec = records.get(playerId);
        return rec == null ? 0 : rec.bestFloor;
    }

    public List<LeaderboardEntry> topLeaderboard(int limit) {
        List<LeaderboardEntry> list = new ArrayList<>();
        for (PlayerRecord rec : records.values()) {
            if (rec.bestFloor > 0) {
                list.add(new LeaderboardEntry(rec.name, rec.bestFloor));
            }
        }
        list.sort(Comparator.comparingInt(LeaderboardEntry::bestFloor).reversed()
                .thenComparing(LeaderboardEntry::playerName));
        return list.size() > limit ? List.copyOf(list.subList(0, limit)) : List.copyOf(list);
    }

    /** Records a cleared floor for a player and grants any newly reached first-clear milestone rewards. */
    public void recordFloorClear(ServerPlayer player, int clearedFloor) {
        UUID id = player.getUUID();
        PlayerRecord rec = records.computeIfAbsent(id, k -> {
            PlayerRecord r = new PlayerRecord();
            r.name = player.getGameProfile().getName();
            return r;
        });
        rec.name = player.getGameProfile().getName();
        boolean dirty = false;
        if (clearedFloor > rec.bestFloor) {
            rec.bestFloor = clearedFloor;
            dirty = true;
        }

        for (int m : MILESTONES) {
            if (clearedFloor >= m && rec.claimedMilestones.add(m)) {
                dirty = true;
                grantMilestoneReward(player, m);
            }
        }
        if (dirty) setDirty();
    }

    private static void grantMilestoneReward(ServerPlayer player, int milestone) {
        int rank = switch (milestone) {
            case 5 -> 2;
            case 10 -> 3;
            case 15, 20 -> 4;
            default -> 5;
        };
        giveItem(player, "l2artifacts:random_" + rank, 2);
        giveItem(player, "l2artifacts:stat_container_" + rank, 1);
        giveItem(player, "simcreative:domain_key_" + rank, 1);

        // Tech-line acceleration rewards for first-time Endless Abyss milestones
        switch (milestone) {
            case 5 -> {
                giveItem(player, "modern_industrialization:titanium_ingot", 4);
                giveItem(player, "simcreative:domain_key_3", 2);
            }
            case 10 -> {
                giveItem(player, "oritech:duratium_ingot", 4);
                giveItem(player, "modern_industrialization:tungsten_ingot", 4);
                giveItem(player, "simcreative:domain_key_4", 2);
            }
            case 15 -> {
                giveItem(player, "oritech:prometheum_ingot", 4);
                giveItem(player, "modern_industrialization:iridium_ingot", 4);
                giveItem(player, "simcreative:domain_key_5", 2);
            }
            case 20 -> {
                giveItem(player, "modern_industrialization:quantum_circuit", 2);
                giveItem(player, "avaritia:crystal_matrix_ingot", 2);
                giveItem(player, "l2artifacts:stat_container_5", 2);
            }
            default -> { }
        }

        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.1F);
        player.sendSystemMessage(Component.translatable("message.simcreative.domain.endless_milestone", milestone)
                .withStyle(ChatFormatting.GOLD));
    }

    private static void giveItem(ServerPlayer player, String itemId, int count) {
        ResourceLocation loc = ResourceLocation.tryParse(itemId);
        if (loc == null || !BuiltInRegistries.ITEM.containsKey(loc)) return;
        Item item = BuiltInRegistries.ITEM.get(loc);
        if (item == Items.AIR) return;
        ItemStack stack = new ItemStack(item, count);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, PlayerRecord> entry : records.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("id", entry.getKey());
            row.putString("name", entry.getValue().name);
            row.putInt("best", entry.getValue().bestFloor);
            int[] arr = entry.getValue().claimedMilestones.stream().mapToInt(Integer::intValue).toArray();
            row.put("milestones", new IntArrayTag(arr));
            list.add(row);
        }
        tag.put("records", list);
        return tag;
    }

    public static EndlessRecordData load(CompoundTag tag, HolderLookup.Provider registries) {
        EndlessRecordData data = new EndlessRecordData();
        ListTag list = tag.getList("records", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            if (!row.hasUUID("id")) continue;
            PlayerRecord rec = new PlayerRecord();
            rec.name = row.getString("name");
            rec.bestFloor = row.getInt("best");
            for (int m : row.getIntArray("milestones")) rec.claimedMilestones.add(m);
            data.records.put(row.getUUID("id"), rec);
        }
        return data;
    }
}
