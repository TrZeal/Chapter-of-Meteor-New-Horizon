package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineTickEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.FarmlandWaterManager;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.ticket.AABBTicket;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Server-side farmland hydration manager and 1:1 per-tile client visual sync
 * for all three Starlight Greenhouses.
 */
public final class GreenhouseVisualSync {
    public static final String TAG_KEY = "cmnh_gh_vis";
    public static final String KEY_WORKING = "w";
    public static final String KEY_TILES = "tiles";
    public static final String KEY_SLOT = "s";
    public static final String KEY_ID = "id";
    public static final String KEY_PROGRESS = "p";
    public static final String KEY_DURATION = "d";

    public record TileVisualEntry(int slotIdx, String seedId, int progressPermille, int durationTicks) {}

    private static final int[][] SMALL_SOIL_OFFSETS = buildInteriorOffsets(3, 11);
    private static final int[][] MEDIUM_SOIL_OFFSETS = buildInteriorOffsets(4, 19);
    private static final int[][] LARGE_SOIL_OFFSETS = buildInteriorOffsets(5, 27);

    private record WaterTicketEntry(BlockPos baseCenter, int radius, AABBTicket ticket) {}

    private static final Map<GlobalPos, WaterTicketEntry> WATER_TICKETS = new HashMap<>();

    private static boolean registered = false;

    private GreenhouseVisualSync() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(GreenhouseVisualSync::onMachineTick);
        NeoForge.EVENT_BUS.addListener(GreenhouseVisualSync::onFarmlandTrample);
        NeoForge.EVENT_BUS.addListener(GreenhouseVisualSync::onLevelUnload);
        CurvyMagicMod.LOGGER.info("Registered Starlight Greenhouse hydration manager & per-tile visual sync.");
    }

    private static int[][] buildInteriorOffsets(int radius, int threshold) {
        List<int[]> list = new ArrayList<>();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (!isInside(dx, 0, dz, threshold)) continue;
                if (isShell(dx, 0, dz, threshold)) continue;
                list.add(new int[]{dx, dz});
            }
        }
        return list.toArray(new int[0][]);
    }

    private static boolean isInside(int dx, int y, int dz, int threshold) {
        return dx * dx + y * y + dz * dz <= threshold;
    }

    private static boolean isShell(int dx, int y, int dz, int threshold) {
        if (!isInside(dx, y, dz, threshold)) return false;
        return !isInside(dx + 1, y, dz, threshold)
            || !isInside(dx - 1, y, dz, threshold)
            || !isInside(dx, y + 1, dz, threshold)
            || !isInside(dx, y, dz + 1, threshold)
            || !isInside(dx, y, dz - 1, threshold);
    }

    private static int radiusFor(ResourceLocation ctrlId) {
        if (HatchSideConfigManager.ID_LARGE_GREENHOUSE.equals(ctrlId)) return 5;
        if (HatchSideConfigManager.ID_MEDIUM_GREENHOUSE.equals(ctrlId)) return 4;
        return 3;
    }

    private static int[][] offsetsFor(ResourceLocation ctrlId) {
        if (HatchSideConfigManager.ID_LARGE_GREENHOUSE.equals(ctrlId)) return LARGE_SOIL_OFFSETS;
        if (HatchSideConfigManager.ID_MEDIUM_GREENHOUSE.equals(ctrlId)) return MEDIUM_SOIL_OFFSETS;
        return SMALL_SOIL_OFFSETS;
    }

    private static BlockPos computeBaseCenter(MBDMultiblockMachine mb, int radius) {
        Direction front = mb.getFrontFacing().orElse(Direction.NORTH);
        if (!front.getAxis().isHorizontal()) front = Direction.NORTH;
        return mb.getPos().relative(front.getOpposite(), radius).below(1);
    }

    private static void ensureHydrationTicket(ServerLevel level, MBDMultiblockMachine mb, ResourceLocation defId) {
        int radius = radiusFor(defId);
        BlockPos ctrlPos = mb.getPos().immutable();
        BlockPos baseCenter = computeBaseCenter(mb, radius).immutable();
        GlobalPos key = GlobalPos.of(level.dimension(), ctrlPos);

        WaterTicketEntry existing = WATER_TICKETS.get(key);
        if (existing != null) {
            if (existing.radius() == radius && existing.baseCenter().equals(baseCenter) && existing.ticket().isValid()) {
                return;
            }
            existing.ticket().invalidate();
            WATER_TICKETS.remove(key);
        }

        AABB area = new AABB(
            baseCenter.getX() - radius,
            baseCenter.getY() - 1,
            baseCenter.getZ() - radius,
            baseCenter.getX() + radius + 1,
            baseCenter.getY() + 2,
            baseCenter.getZ() + radius + 1
        );
        AABBTicket ticket = FarmlandWaterManager.addAABBTicket(level, area);
        ticket.validate();
        WATER_TICKETS.put(key, new WaterTicketEntry(baseCenter, radius, ticket));
    }

    private static void hydrateInteriorSoil(ServerLevel level, MBDMultiblockMachine mb, ResourceLocation defId) {
        int radius = radiusFor(defId);
        BlockPos baseCenter = computeBaseCenter(mb, radius);
        int[][] offsets = offsetsFor(defId);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int[] off : offsets) {
            cursor.set(baseCenter.getX() + off[0], baseCenter.getY(), baseCenter.getZ() + off[1]);
            if (!level.isLoaded(cursor)) continue;
            BlockState st = level.getBlockState(cursor);
            if (st.hasProperty(BlockStateProperties.MOISTURE)) {
                int cur = st.getValue(BlockStateProperties.MOISTURE);
                if (cur < FarmBlock.MAX_MOISTURE) {
                    level.setBlock(cursor, st.setValue(BlockStateProperties.MOISTURE, FarmBlock.MAX_MOISTURE), 2);
                }
            }
        }
    }

    private static void pruneInvalidTickets(ServerLevel level) {
        Iterator<Map.Entry<GlobalPos, WaterTicketEntry>> it = WATER_TICKETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<GlobalPos, WaterTicketEntry> entry = it.next();
            GlobalPos gp = entry.getKey();
            if (!gp.dimension().equals(level.dimension())) continue;
            BlockPos pos = gp.pos();
            if (!level.isLoaded(pos)) {
                entry.getValue().ticket().invalidate();
                it.remove();
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            boolean validCtrl = be instanceof IMachineBlockEntity mbe
                && mbe.getMetaMachine() instanceof MBDMultiblockMachine mb
                && !mb.isInValid()
                && HatchSideConfigManager.isGreenhouseControllerId(mb.getDefinition().id());
            if (!validCtrl) {
                entry.getValue().ticket().invalidate();
                it.remove();
            }
        }
    }

    private static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        BlockPos pos = event.getPos();
        if (FarmlandWaterManager.hasBlockWaterTicket(serverLevel, pos)) {
            event.setCanceled(true);
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        Iterator<Map.Entry<GlobalPos, WaterTicketEntry>> it = WATER_TICKETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<GlobalPos, WaterTicketEntry> entry = it.next();
            if (entry.getKey().dimension().equals(serverLevel.dimension())) {
                entry.getValue().ticket().invalidate();
                it.remove();
            }
        }
    }

    private static void onMachineTick(MachineTickEvent event) {
        MBDMachine raw = event.machine;
        if (!(raw instanceof MBDMultiblockMachine mb)) return;
        ResourceLocation defId = mb.getDefinition().id();
        if (!HatchSideConfigManager.isGreenhouseControllerId(defId)) return;

        Level level = mb.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) return;
        long gameTime = serverLevel.getGameTime();
        if ((gameTime % 4L) != 0L) return;

        ensureHydrationTicket(serverLevel, mb, defId);

        if ((gameTime % 20L) == 0L) {
            if (mb.isFormed()) {
                hydrateInteriorSoil(serverLevel, mb, defId);
            }
            if ((gameTime % 100L) == 0L) {
                pruneInvalidTickets(serverLevel);
            }
        }
    }

    public static void syncTileVisuals(MBDMultiblockMachine mb, boolean working, List<TileVisualEntry> tiles) {
        CompoundTag nextTag = new CompoundTag();
        boolean active = working && !tiles.isEmpty();
        nextTag.putBoolean(KEY_WORKING, active);
        ListTag list = new ListTag();
        if (active) {
            for (TileVisualEntry e : tiles) {
                CompoundTag entry = new CompoundTag();
                entry.putInt(KEY_SLOT, e.slotIdx());
                entry.putString(KEY_ID, e.seedId());
                entry.putInt(KEY_PROGRESS, e.progressPermille());
                entry.putInt(KEY_DURATION, e.durationTicks());
                list.add(entry);
            }
        }
        nextTag.put(KEY_TILES, list);

        CompoundTag custom = mb.getCustomData();
        CompoundTag prevTag = (custom != null && custom.contains(TAG_KEY, Tag.TAG_COMPOUND))
            ? custom.getCompound(TAG_KEY)
            : null;
        if (!shouldSync(prevTag, nextTag)) return;

        CompoundTag copy = custom == null ? new CompoundTag() : custom.copy();
        copy.put(TAG_KEY, nextTag);
        mb.setCustomData(copy);
    }

    private static boolean shouldSync(CompoundTag prev, CompoundTag next) {
        if (prev == null) return next.getBoolean(KEY_WORKING);
        boolean pw = prev.getBoolean(KEY_WORKING);
        boolean nw = next.getBoolean(KEY_WORKING);
        if (pw != nw) return true;
        if (!nw) return false;

        ListTag pl = prev.getList(KEY_TILES, Tag.TAG_COMPOUND);
        ListTag nl = next.getList(KEY_TILES, Tag.TAG_COMPOUND);
        if (pl.size() != nl.size()) return true;
        for (int i = 0; i < nl.size(); i++) {
            CompoundTag pe = pl.getCompound(i);
            CompoundTag ne = nl.getCompound(i);
            if (pe.getInt(KEY_SLOT) != ne.getInt(KEY_SLOT)) return true;
            if (!pe.getString(KEY_ID).equals(ne.getString(KEY_ID))) return true;
            if (pe.getInt(KEY_DURATION) != ne.getInt(KEY_DURATION)) return true;
            int pp = pe.getInt(KEY_PROGRESS);
            int np = ne.getInt(KEY_PROGRESS);
            if (np < pp || Math.abs(np - pp) >= 14) return true;
        }
        return false;
    }
}
