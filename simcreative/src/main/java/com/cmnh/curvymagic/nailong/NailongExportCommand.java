package com.cmnh.curvymagic.nailong;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.api.machine.IMultiPart;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Admin commands for exporting hand-edited custom CMNH MBD2 multiblock structures in-game
 * directly into MBD2-ready JSON under {@code config/cmnh_exports/}:
 * <ul>
 *   <li>{@code /cmnh export_mb [from to]} (alias {@code /cmnh export_multiblock [from to]}) —
 *       exports any custom {@code cmnh:*} MBD2 multiblock controller structure.</li>
 *   <li>{@code /cmnh export_nailong [from to]} — legacy alias restricted to the two Nailong cores.</li>
 * </ul>
 */
public final class NailongExportCommand {
    private static final String CUSTOM_NAMESPACE = "cmnh";
    private static final String LIGHT_BLOCK_ID = "minecraft:light";

    private static final int MAX_EXPORT_BLOCKS = 60_000;
    private static final int AUTO_SEARCH_RADIUS = 14;
    private static final int NAILONG_SEED_RAY_RANGE = 24;
    private static final int GENERAL_SEED_RAY_RANGE = 6;
    private static final int BFS_HORIZ_LIMIT = 32;
    private static final int BFS_DOWN_LIMIT = -36;
    private static final int BFS_UP_LIMIT = 50;
    private static final long MAX_BOX_VOLUME = 500_000L;

    private static final Set<String> EXCLUDED_TERRAIN = Set.of(
        "minecraft:grass_block",
        "minecraft:dirt",
        "minecraft:coarse_dirt",
        "minecraft:rooted_dirt",
        "minecraft:podzol",
        "minecraft:mycelium",
        "minecraft:mud",
        "minecraft:stone",
        "minecraft:deepslate",
        "minecraft:bedrock",
        "minecraft:sand",
        "minecraft:red_sand",
        "minecraft:gravel",
        "minecraft:water",
        "minecraft:lava",
        "minecraft:short_grass",
        "minecraft:tall_grass",
        "minecraft:fern",
        "minecraft:large_fern",
        "minecraft:snow",
        "minecraft:snow_block",
        "minecraft:netherrack",
        "minecraft:end_stone"
    );

    private static final Set<String> NAILONG_EXCLUDED_DEVICE_NAMESPACES = Set.of(
        "curvy_pipes",
        "ars_nouveau",
        "botania",
        "pneumaticcraft",
        "mekanism",
        "ae2",
        "simcreative"
    );

    private static final Map<String, Character> NAILONG_FIXED_SYMBOLS = Map.ofEntries(
        Map.entry("cmnh:yellow_peach", 'Y'),
        Map.entry("cmnh:egg_yolk", 'S'),
        Map.entry("cmnh:egg_white", 'W'),
        Map.entry("cmnh:milk_algae", 'G'),
        Map.entry("cmnh:longan_pit", 'K'),
        Map.entry("minecraft:yellow_concrete", 'Y'),
        Map.entry("minecraft:yellow_terracotta", 'S'),
        Map.entry("minecraft:smooth_sandstone", 'W'),
        Map.entry("minecraft:lime_concrete", 'G'),
        Map.entry("minecraft:black_concrete", 'K'),
        Map.entry("minecraft:ochre_froglight", 'L')
    );

    private static final String NAILONG_FALLBACK_SYMBOLS =
        "ADEFHIJMNOPQRTUVXZ0123456789abcdefghijklmnopqrstuvwxyz";

    private static final String GENERAL_SYMBOL_POOL =
        "ABDEFGHIJKLMNOPQRSTUVWXYZ0123456789abcdefghijklmnopqrstuvwxyz";

    /** 16 canonical belly ray directions [left, up, front] matching NailongControllerManager. */
    private static final double[][] TETHER_DIRS = {
        { 0.00,  0.00,  1.00},
        {-0.85,  0.00,  0.52},
        { 0.85,  0.00,  0.52},
        {-1.00,  0.00,  0.00},
        { 1.00,  0.00,  0.00},
        {-0.76,  0.50,  0.41},
        { 0.76,  0.50,  0.41},
        {-0.78, -0.48,  0.39},
        { 0.78, -0.48,  0.39},
        {-0.76,  0.50, -0.41},
        { 0.76,  0.50, -0.41},
        {-0.70, -0.40, -0.59},
        { 0.70, -0.40, -0.59},
        { 0.00,  1.00,  0.00},
        {-0.41,  0.83,  0.37},
        { 0.41,  0.83, -0.37}
    };

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static boolean registered = false;

    private NailongExportCommand() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> register(e.getDispatcher()));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("cmnh")
                .then(Commands.literal("export_mb")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> executeAuto(ctx, false))
                    .then(Commands.argument("from", BlockPosArgument.blockPos())
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .executes(ctx -> executeBox(ctx, false)))))
                .then(Commands.literal("export_multiblock")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> executeAuto(ctx, false))
                    .then(Commands.argument("from", BlockPosArgument.blockPos())
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .executes(ctx -> executeBox(ctx, false)))))
                .then(Commands.literal("export_nailong")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> executeAuto(ctx, true))
                    .then(Commands.argument("from", BlockPosArgument.blockPos())
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .executes(ctx -> executeBox(ctx, true)))))
        );
    }

    private static int executeAuto(CommandContext<CommandSourceStack> ctx, boolean nailongOnly) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        ServerPlayer player = source.getPlayer();
        String cmdName = nailongOnly ? "/cmnh export_nailong" : "/cmnh export_mb";
        if (player == null) {
            source.sendFailure(Component.literal("§c无参数模式仅支持玩家在游戏内执行，请使用 " + cmdName + " <from> <to>。"));
            return 0;
        }

        BlockPos ctrlPos = findControllerAuto(level, player, nailongOnly);
        if (ctrlPos == null) {
            String targetDesc = nailongOnly ? "奶龙核心控制器" : "自制 MBD2 多方块控制器（cmnh:*）";
            source.sendFailure(Component.literal("§c未在准星 20 格内或周围 ±14 格内找到" + targetDesc + "。"));
            return 0;
        }

        ResourceLocation ctrlId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(ctrlPos).getBlock());
        boolean isNailong = NailongControllerManager.isNailongControllerId(ctrlId);

        Map<BlockPos, String> collected = collectByAutoBfs(level, ctrlPos, isNailong, cmdName, source);
        if (collected == null) return 0;

        return exportCollected(source, level, ctrlPos, collected, true);
    }

    private static int executeBox(CommandContext<CommandSourceStack> ctx, boolean nailongOnly) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        BlockPos from = BlockPosArgument.getBlockPos(ctx, "from");
        BlockPos to = BlockPosArgument.getBlockPos(ctx, "to");

        int minX = Math.min(from.getX(), to.getX());
        int minY = Math.min(from.getY(), to.getY());
        int minZ = Math.min(from.getZ(), to.getZ());
        int maxX = Math.max(from.getX(), to.getX());
        int maxY = Math.max(from.getY(), to.getY());
        int maxZ = Math.max(from.getZ(), to.getZ());

        long vol = (long) (maxX - minX + 1) * (long) (maxY - minY + 1) * (long) (maxZ - minZ + 1);
        if (vol > MAX_BOX_VOLUME) {
            source.sendFailure(Component.literal("§c选区体积过大（超过 500,000 格上限），请缩小框选范围。"));
            return 0;
        }

        BlockPos ctrlPos = null;
        int ctrlCount = 0;
        Map<BlockPos, String> collected = new HashMap<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    cursor.set(x, y, z);
                    if (!level.isLoaded(cursor)) continue;
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) continue;
                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    if (id == null || LIGHT_BLOCK_ID.equals(id.toString())) continue;

                    if (isTargetController(level, cursor, id, nailongOnly)) {
                        ctrlPos = cursor.immutable();
                        ctrlCount++;
                        collected.put(ctrlPos, id.toString());
                        continue;
                    }
                    if (nailongOnly && isNailongExcludedDevice(level, cursor, id)) continue;

                    collected.put(cursor.immutable(), id.toString());
                    if (collected.size() > MAX_EXPORT_BLOCKS) {
                        source.sendFailure(Component.literal("§c选区内有效方块超过 " + MAX_EXPORT_BLOCKS + " 上限，请缩小范围或排除无关建筑。"));
                        return 0;
                    }
                }
            }
        }

        String targetDesc = nailongOnly ? "奶龙核心控制器" : "自制 MBD2 多方块控制器（cmnh:*）";
        if (ctrlCount == 0 || ctrlPos == null) {
            source.sendFailure(Component.literal("§c选区内未找到" + targetDesc + "。"));
            return 0;
        }
        if (ctrlCount > 1) {
            source.sendFailure(Component.literal("§c选区内检测到 " + ctrlCount + " 个" + targetDesc + "，请仅框选单座多方块结构。"));
            return 0;
        }

        return exportCollected(source, level, ctrlPos, collected, false);
    }

    private static boolean isTargetController(
        ServerLevel level,
        BlockPos pos,
        ResourceLocation id,
        boolean nailongOnly
    ) {
        if (id == null) return false;
        if (nailongOnly) {
            return NailongControllerManager.isNailongControllerId(id);
        }
        return isCustomMbd2Controller(level, pos, id);
    }

    private static boolean isCustomMbd2Controller(ServerLevel level, BlockPos pos, ResourceLocation id) {
        if (id == null || !CUSTOM_NAMESPACE.equals(id.getNamespace())) return false;
        if (NailongControllerManager.isNailongControllerId(id)) return true;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;
        var opt = IMachine.ofMachine(be);
        return opt.isPresent() && opt.get() instanceof MBDMultiblockMachine;
    }

    private static BlockPos findControllerAuto(ServerLevel level, ServerPlayer player, boolean nailongOnly) {
        HitResult hit = player.pick(20.0, 0.0f, false);
        if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = bhr.getBlockPos();
            if (level.isLoaded(hitPos)) {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(hitPos).getBlock());
                if (isTargetController(level, hitPos, id, nailongOnly)) {
                    return hitPos.immutable();
                }
            }
        }

        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();

        for (int dy = -AUTO_SEARCH_RADIUS; dy <= AUTO_SEARCH_RADIUS; dy++) {
            int y = oy + dy;
            if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) continue;
            for (int dz = -AUTO_SEARCH_RADIUS; dz <= AUTO_SEARCH_RADIUS; dz++) {
                for (int dx = -AUTO_SEARCH_RADIUS; dx <= AUTO_SEARCH_RADIUS; dx++) {
                    cursor.set(ox + dx, y, oz + dz);
                    if (!level.isLoaded(cursor)) continue;
                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(cursor).getBlock());
                    if (isTargetController(level, cursor, id, nailongOnly)) {
                        double dSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                        if (dSq < bestDistSq) {
                            bestDistSq = dSq;
                            best = cursor.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    private static Map<BlockPos, String> collectByAutoBfs(
        ServerLevel level,
        BlockPos ctrlPos,
        boolean isNailong,
        String cmdName,
        CommandSourceStack source
    ) {
        Map<BlockPos, String> collected = new HashMap<>();
        ResourceLocation ctrlId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(ctrlPos).getBlock());
        BlockPos ctrlImm = ctrlPos.immutable();
        collected.put(ctrlImm, ctrlId.toString());

        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        visited.add(ctrlImm);

        if (!isNailong) {
            // Standard MBD2 multiblock controllers sit directly on or adjacent to their frame
            queue.add(ctrlImm);
        }

        int rayRange = isNailong ? NAILONG_SEED_RAY_RANGE : GENERAL_SEED_RAY_RANGE;
        for (int sy = -1; sy <= 1; sy++) {
            for (int sz = -1; sz <= 1; sz++) {
                for (int sx = -1; sx <= 1; sx++) {
                    if (sx == 0 && sy == 0 && sz == 0) continue;
                    for (int step = 1; step <= rayRange; step++) {
                        BlockPos p = ctrlPos.offset(sx * step, sy * step, sz * step);
                        if (!level.isLoaded(p)) break;
                        BlockState st = level.getBlockState(p);
                        if (st.isAir()) continue;
                        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
                        if (isAutoBfsExcluded(level, p, id, isNailong)) {
                            continue;
                        }
                        BlockPos imm = p.immutable();
                        if (visited.add(imm)) {
                            collected.put(imm, id.toString());
                            queue.add(imm);
                        }
                        break;
                    }
                }
            }
        }

        if (queue.isEmpty()) {
            source.sendFailure(Component.literal("§c未能在控制器周围扫描到有效结构方块，请改用 " + cmdName + " <from> <to> 手动框选。"));
            return null;
        }

        int cx = ctrlPos.getX();
        int cy = ctrlPos.getY();
        int cz = ctrlPos.getZ();

        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            int bx = cur.getX();
            int by = cur.getY();
            int bz = cur.getZ();

            for (int dy = -1; dy <= 1; dy++) {
                int ny = by + dy;
                int relY = ny - cy;
                if (relY < BFS_DOWN_LIMIT || relY > BFS_UP_LIMIT) continue;
                if (ny < level.getMinBuildHeight() || ny >= level.getMaxBuildHeight()) continue;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = bz + dz;
                    if (Math.abs(nz - cz) > BFS_HORIZ_LIMIT) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        int nx = bx + dx;
                        if (Math.abs(nx - cx) > BFS_HORIZ_LIMIT) continue;
                        BlockPos next = new BlockPos(nx, ny, nz);
                        if (visited.contains(next)) continue;
                        if (!level.isLoaded(next)) continue;
                        BlockState st = level.getBlockState(next);
                        if (st.isAir()) continue;
                        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
                        if (isAutoBfsExcluded(level, next, id, isNailong)) continue;

                        visited.add(next);
                        collected.put(next, id.toString());
                        if (collected.size() > MAX_EXPORT_BLOCKS) {
                            source.sendFailure(Component.literal(
                                "§c自动扫描方块数超过 " + MAX_EXPORT_BLOCKS + " 上限，可能与周围建筑相连；请改用 " + cmdName + " <from> <to> 手动框选。"
                            ));
                            return null;
                        }
                        queue.add(next);
                    }
                }
            }
        }

        return collected;
    }

    private static int exportCollected(
        CommandSourceStack source,
        ServerLevel level,
        BlockPos ctrlPos,
        Map<BlockPos, String> collected,
        boolean usedAutoBfs
    ) {
        if (collected.size() <= 1) {
            source.sendFailure(Component.literal("§c未检测到有效的多方块结构方块。"));
            return 0;
        }

        BlockState ctrlState = level.getBlockState(ctrlPos);
        ResourceLocation ctrlId = BuiltInRegistries.BLOCK.getKey(ctrlState.getBlock());
        boolean isNailong = NailongControllerManager.isNailongControllerId(ctrlId);
        boolean isChubby = NailongControllerManager.ID_CHUBBY.equals(ctrlId);
        boolean isNaidou = NailongControllerManager.ID_NAIDOU.equals(ctrlId);

        String displayName;
        String fileBaseName;
        if (isNailong) {
            displayName = isChubby ? "圆墩墩奶龙核心" : (isNaidou ? "奶豆核心" : "肌肉奶龙核心");
            fileBaseName = isChubby ? "chubby_nailong" : (isNaidou ? "naidou" : "muscular_nailong");
        } else {
            displayName = ctrlState.getBlock().getName().getString();
            fileBaseName = ctrlId.getPath();
        }

        Direction front = resolveControllerFront(level, ctrlPos);
        Direction left = front.getCounterClockWise();

        // Project all world positions to MBD2 local coordinates [left, up, front] relative to ctrlPos
        List<int[]> localCoords = new ArrayList<>(collected.size());
        List<String> blockIds = new ArrayList<>(collected.size());
        Map<String, Integer> blockCounts = new HashMap<>();
        Set<String> detectedHatches = new LinkedHashSet<>();

        int minX = 0, maxX = 0;
        int minY = 0, maxY = 0;
        int minZ = 0, maxZ = 0;

        for (Map.Entry<BlockPos, String> e : collected.entrySet()) {
            BlockPos p = e.getKey();
            String bid = e.getValue();
            int rx = p.getX() - ctrlPos.getX();
            int ry = p.getY() - ctrlPos.getY();
            int rz = p.getZ() - ctrlPos.getZ();

            int lx = rx * left.getStepX() + rz * left.getStepZ();
            int ly = ry;
            int lz = rx * front.getStepX() + rz * front.getStepZ();

            if (lx < minX) minX = lx;
            if (lx > maxX) maxX = lx;
            if (ly < minY) minY = ly;
            if (ly > maxY) maxY = ly;
            if (lz < minZ) minZ = lz;
            if (lz > maxZ) maxZ = lz;

            localCoords.add(new int[]{lx, ly, lz});
            blockIds.add(bid);
            blockCounts.merge(bid, 1, Integer::sum);

            if (!p.equals(ctrlPos) && isMbd2Hatch(level, p)) {
                detectedHatches.add(bid);
            }
        }

        // Assign clean single-character palette symbols
        Map<String, Character> blockToChar = isNailong
            ? assignNailongPalette(blockCounts.keySet(), ctrlId.toString(), isChubby)
            : assignGeneralPalette(blockCounts, ctrlId.toString());
        if (blockToChar == null) {
            source.sendFailure(Component.literal("§c结构包含的不同方块种类超过单字符调色盘上限（60 种），请减少杂项方块后重试。"));
            return 0;
        }

        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        int depth = maxZ - minZ + 1;
        int ctrlGx = -minX;
        int ctrlGy = -minY;
        int ctrlGz = -minZ;

        char[][][] grid = new char[depth][height][width];
        for (int z = 0; z < depth; z++) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    grid[z][y][x] = ' ';
                }
            }
        }

        for (int i = 0; i < localCoords.size(); i++) {
            int[] lc = localCoords.get(i);
            int gx = lc[0] - minX;
            int gy = lc[1] - minY;
            int gz = lc[2] - minZ;
            String bid = blockIds.get(i);
            char ch = (gx == ctrlGx && gy == ctrlGy && gz == ctrlGz) ? 'C' : blockToChar.get(bid);
            grid[gz][gy][gx] = ch;
        }
        grid[ctrlGz][ctrlGy][ctrlGx] = 'C';

        int cVerify = 0;
        for (int z = 0; z < depth; z++) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (grid[z][y][x] == 'C') cVerify++;
                }
            }
        }
        if (cVerify != 1) {
            source.sendFailure(Component.literal("§c导出校验失败：主控字符 C 数量异常（" + cVerify + "）。"));
            return 0;
        }

        int[][] tethers = null;
        if (isNailong) {
            Set<Character> skipTetherChars = new HashSet<>();
            Character lanternSym = blockToChar.get("torchmaster:feral_flare_lantern");
            if (lanternSym != null) {
                skipTetherChars.add(lanternSym);
            }
            tethers = computeTethers(grid, width, height, depth, ctrlGx, ctrlGy, ctrlGz, skipTetherChars);
        }

        // Build structured JSON
        JsonObject root = new JsonObject();
        if (isNailong) {
            root.addProperty("type", isChubby ? "chubby" : (isNaidou ? "naidou" : "muscular"));
        }
        root.addProperty("name", ctrlId.getPath());
        root.addProperty("controllerId", ctrlId.toString());
        root.addProperty("front", front.getSerializedName());

        JsonArray sizeArr = new JsonArray();
        sizeArr.add(width);
        sizeArr.add(height);
        sizeArr.add(depth);
        root.add("size", sizeArr);

        JsonArray ctrlArr = new JsonArray();
        ctrlArr.add(ctrlGx);
        ctrlArr.add(ctrlGy);
        ctrlArr.add(ctrlGz);
        root.add("ctrl", ctrlArr);

        JsonObject paletteObj = new JsonObject();
        paletteObj.addProperty("C", ctrlId.toString());
        List<Map.Entry<String, Character>> sortedPalette = new ArrayList<>(blockToChar.entrySet());
        sortedPalette.sort(Comparator.comparingInt(e -> e.getValue()));
        for (Map.Entry<String, Character> e : sortedPalette) {
            if (e.getKey().equals(ctrlId.toString())) continue;
            paletteObj.addProperty(String.valueOf(e.getValue()), e.getKey());
        }
        root.add("palette", paletteObj);

        if (!detectedHatches.isEmpty()) {
            JsonArray hatchesArr = new JsonArray();
            for (String h : detectedHatches) {
                hatchesArr.add(h);
            }
            root.add("hatches", hatchesArr);
        }

        if (tethers != null) {
            JsonArray tethersArr = new JsonArray();
            for (int[] t : tethers) {
                JsonArray ta = new JsonArray();
                ta.add(t[0]);
                ta.add(t[1]);
                ta.add(t[2]);
                tethersArr.add(ta);
            }
            root.add("tethers", tethersArr);
        }

        JsonObject countsObj = new JsonObject();
        List<Map.Entry<String, Integer>> sortedCounts = new ArrayList<>(blockCounts.entrySet());
        sortedCounts.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Integer> e : sortedCounts) {
            countsObj.addProperty(e.getKey(), e.getValue());
        }
        root.add("blockCounts", countsObj);

        JsonArray aislesArr = new JsonArray();
        for (int z = 0; z < depth; z++) {
            JsonArray layerArr = new JsonArray();
            for (int y = 0; y < height; y++) {
                layerArr.add(new String(grid[z][y]));
            }
            aislesArr.add(layerArr);
        }
        root.add("aisles", aislesArr);

        Path outPath = FMLPaths.CONFIGDIR.get().resolve("cmnh_exports").resolve(fileBaseName + ".json");
        try {
            Files.createDirectories(outPath.getParent());
            Files.writeString(outPath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            CurvyMagicMod.LOGGER.error("Failed to write MBD2 multiblock export JSON to {}", outPath, ex);
            source.sendFailure(Component.literal("§c写入导出文件失败：" + ex.getMessage()));
            return 0;
        }

        int totalBlocks = collected.size();
        int materialCount = paletteObj.size();
        String extraInfo = tethers != null
            ? " §7| §f能量锚点 " + tethers.length
            : (detectedHatches.isEmpty() ? "" : " §7| §f仓口种类 " + detectedHatches.size());
        String bfsHint = (usedAutoBfs && !isNailong)
            ? "\n§8提示：自动扫描会跳过泥土/水等地形方块；若含泥土/水或紧邻地面，请改用 /cmnh export_mb <x1 y1 z1> <x2 y2 z2> 精确框选。"
            : "";

        source.sendSuccess(() -> Component.literal(
            "§a已导出 " + displayName + " §7(" + ctrlId + ") §7| §f尺寸 " + width + "×" + height + "×" + depth
                + " §7| §f方块 " + totalBlocks
                + " §7| §f材质 " + materialCount
                + extraInfo
                + "\n§7保存路径：§e" + outPath.toAbsolutePath()
                + bfsHint
        ), true);
        return 1;
    }

    private static Direction resolveControllerFront(ServerLevel level, BlockPos ctrlPos) {
        BlockEntity be = level.getBlockEntity(ctrlPos);
        if (be != null) {
            var opt = IMachine.ofMachine(be);
            if (opt.isPresent() && opt.get() instanceof MBDMachine mb) {
                Direction d = mb.getFrontFacing().orElse(null);
                if (d != null && d.getAxis().isHorizontal()) return d;
            }
        }
        BlockState st = level.getBlockState(ctrlPos);
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction d = st.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if (d.getAxis().isHorizontal()) return d;
        }
        if (st.hasProperty(BlockStateProperties.FACING)) {
            Direction d = st.getValue(BlockStateProperties.FACING);
            if (d.getAxis().isHorizontal()) return d;
        }
        return Direction.NORTH;
    }

    private static Map<String, Character> assignNailongPalette(Set<String> presentIds, String ctrlId, boolean isChubby) {
        Map<String, Character> map = new LinkedHashMap<>();
        Set<Character> used = new HashSet<>();
        used.add('C');
        used.add(' ');

        // 1. Fixed semantic mappings (supports both custom cmnh:* blocks and legacy vanilla blocks)
        for (Map.Entry<String, Character> e : NAILONG_FIXED_SYMBOLS.entrySet()) {
            if (presentIds.contains(e.getKey()) && !used.contains(e.getValue())) {
                map.put(e.getKey(), e.getValue());
                used.add(e.getValue());
            }
        }

        // 2. Dark accent block ('B'): gloves/coconut or gray/brown terracotta
        String[] darkOrder = isChubby
            ? new String[]{"cmnh:flavor_gradient_gloves", "minecraft:gray_terracotta", "cmnh:brown_coconut", "minecraft:brown_terracotta"}
            : new String[]{"cmnh:brown_coconut", "minecraft:brown_terracotta", "cmnh:flavor_gradient_gloves", "minecraft:gray_terracotta"};
        for (String darkId : darkOrder) {
            if (presentIds.contains(darkId) && !map.containsKey(darkId)) {
                map.put(darkId, 'B');
                used.add('B');
                break;
            }
        }

        // 3. Remaining block types sorted deterministically
        List<String> extras = new ArrayList<>();
        for (String id : presentIds) {
            if (id.equals(ctrlId) || map.containsKey(id)) continue;
            extras.add(id);
        }
        extras.sort(String::compareTo);

        int poolIdx = 0;
        for (String id : extras) {
            Character assigned = null;
            while (poolIdx < NAILONG_FALLBACK_SYMBOLS.length()) {
                char cand = NAILONG_FALLBACK_SYMBOLS.charAt(poolIdx++);
                if (!used.contains(cand)) {
                    assigned = cand;
                    used.add(cand);
                    break;
                }
            }
            if (assigned == null) return null;
            map.put(id, assigned);
        }
        return map;
    }

    private static Map<String, Character> assignGeneralPalette(Map<String, Integer> blockCounts, String ctrlId) {
        Map<String, Character> map = new LinkedHashMap<>();
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>();
        for (Map.Entry<String, Integer> e : blockCounts.entrySet()) {
            if (e.getKey().equals(ctrlId)) continue;
            sorted.add(e);
        }
        sorted.sort((a, b) -> {
            int cmp = Integer.compare(b.getValue(), a.getValue());
            return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
        });

        if (sorted.size() > GENERAL_SYMBOL_POOL.length()) {
            return null;
        }
        for (int i = 0; i < sorted.size(); i++) {
            map.put(sorted.get(i).getKey(), GENERAL_SYMBOL_POOL.charAt(i));
        }
        return map;
    }

    private static int[][] computeTethers(
        char[][][] grid,
        int width,
        int height,
        int depth,
        int cx,
        int cy,
        int cz,
        Set<Character> skipChars
    ) {
        List<int[]> solidOffsets = new ArrayList<>();
        for (int z = 0; z < depth; z++) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    char ch = grid[z][y][x];
                    if (ch != ' ' && ch != 'C' && !skipChars.contains(ch)) {
                        solidOffsets.add(new int[]{x - cx, y - cy, z - cz});
                    }
                }
            }
        }

        double maxDist = Math.sqrt((double) width * width + (double) height * height + (double) depth * depth) + 2.0;
        int[][] result = new int[TETHER_DIRS.length][3];
        Set<String> usedAnchors = new HashSet<>();

        for (int i = 0; i < TETHER_DIRS.length; i++) {
            double vx = TETHER_DIRS[i][0];
            double vy = TETHER_DIRS[i][1];
            double vz = TETHER_DIRS[i][2];
            double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
            vx /= len;
            vy /= len;
            vz /= len;

            int[] hit = null;
            for (double t = 1.0; t <= maxDist; t += 0.25) {
                int gx = (int) Math.floor(cx + 0.5 + vx * t);
                int gy = (int) Math.floor(cy + 0.5 + vy * t);
                int gz = (int) Math.floor(cz + 0.5 + vz * t);
                if (gx < 0 || gx >= width || gy < 0 || gy >= height || gz < 0 || gz >= depth) {
                    break;
                }
                if (gx == cx && gy == cy && gz == cz) continue;
                char ch = grid[gz][gy][gx];
                if (ch != ' ' && ch != 'C' && !skipChars.contains(ch)) {
                    int[] cand = new int[]{gx - cx, gy - cy, gz - cz};
                    if (!usedAnchors.contains(cand[0] + "," + cand[1] + "," + cand[2])) {
                        hit = cand;
                    }
                    break;
                }
            }

            if (hit == null && !solidOffsets.isEmpty()) {
                double bestScore = -Double.MAX_VALUE;
                int[] best = null;
                for (int[] off : solidOffsets) {
                    if (usedAnchors.contains(off[0] + "," + off[1] + "," + off[2])) continue;
                    double d = Math.sqrt((double) off[0] * off[0] + (double) off[1] * off[1] + (double) off[2] * off[2]);
                    if (d < 1.0) continue;
                    double dot = (off[0] * vx + off[1] * vy + off[2] * vz) / d;
                    double score = dot - d * 0.002;
                    if (score > bestScore) {
                        bestScore = score;
                        best = off;
                    }
                }
                if (best != null) {
                    hit = new int[]{best[0], best[1], best[2]};
                }
            }

            if (hit == null) {
                hit = new int[]{0, 1, 0};
            }
            usedAnchors.add(hit[0] + "," + hit[1] + "," + hit[2]);
            result[i] = hit;
        }

        return result;
    }

    private static boolean isMbd2Hatch(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;
        var opt = IMachine.ofMachine(be);
        return opt.isPresent() && opt.get() instanceof IMultiPart;
    }

    private static boolean isExcludedTerrain(ResourceLocation id) {
        return id != null && EXCLUDED_TERRAIN.contains(id.toString());
    }

    private static boolean isNailongExcludedDevice(ServerLevel level, BlockPos pos, ResourceLocation id) {
        if (id == null) return false;
        if (LIGHT_BLOCK_ID.equals(id.toString())) return true;
        if (NAILONG_EXCLUDED_DEVICE_NAMESPACES.contains(id.getNamespace())) return true;
        if ("curvy_magic".equals(id.getNamespace()) && id.getPath().startsWith("jarred_")) return true;
        // Exclude MBD2 hatches or other controllers inside Nailong belly, while keeping cmnh:* building blocks
        return CUSTOM_NAMESPACE.equals(id.getNamespace()) && isMbd2Hatch(level, pos);
    }

    private static boolean isAutoBfsExcluded(ServerLevel level, BlockPos pos, ResourceLocation id, boolean isNailong) {
        if (id == null || LIGHT_BLOCK_ID.equals(id.toString())) return true;
        if (isExcludedTerrain(id)) return true;
        if (isNailong) {
            return isNailongExcludedDevice(level, pos, id);
        }
        // For general MBD2 multiblocks in auto-BFS mode, keep all mod blocks & hatches; only skip pipes and jarred mobs
        if ("curvy_pipes".equals(id.getNamespace())) return true;
        return "curvy_magic".equals(id.getNamespace()) && id.getPath().startsWith("jarred_");
    }
}
