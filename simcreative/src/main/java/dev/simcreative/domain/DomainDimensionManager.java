package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Dynamically creates, registers, unloads, and deletes ephemeral per-party ServerLevel instances
 * backed by the synced simcreative:domain_arena DimensionType.
 */
public final class DomainDimensionManager {
    public static final String INSTANCE_PATH_PREFIX = "domain_inst_";
    public static final ResourceKey<DimensionType> DOMAIN_DIM_TYPE = ResourceKey.create(
            Registries.DIMENSION_TYPE,
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_arena"));

    private static final AtomicLong SEQUENCE = new AtomicLong(1);
    private static Field storageAccessField;
    private static Field executorField;

    private static final ChunkProgressListener NO_OP_PROGRESS = new ChunkProgressListener() {
        @Override public void updateSpawnPos(ChunkPos center) { }
        @Override public void onStatusChange(ChunkPos chunkPos, ChunkStatus status) { }
        @Override public void start() { }
        @Override public void stop() { }
    };

    private DomainDimensionManager() { }

    public static boolean isDomainDimension(ResourceKey<Level> key) {
        return key != null
                && SimCreativeMod.MODID.equals(key.location().getNamespace())
                && key.location().getPath().startsWith(INSTANCE_PATH_PREFIX);
    }

    public static boolean isDomainLevel(Level level) {
        return level != null && isDomainDimension(level.dimension());
    }

    /** Allocates and registers a fresh void ServerLevel centered at (0, 64, 0). */
    public static ServerLevel createInstanceLevel(MinecraftServer server, String domainSlug) {
        String safeSlug = domainSlug == null ? "run" : domainSlug.replaceAll("[^a-z0-9_]", "_");
        if (safeSlug.length() > 24) safeSlug = safeSlug.substring(0, 24);
        long seq = SEQUENCE.getAndIncrement();
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(
                SimCreativeMod.MODID, INSTANCE_PATH_PREFIX + seq + "_" + safeSlug);
        ResourceKey<Level> levelKey = ResourceKey.create(Registries.DIMENSION, loc);

        LevelStorageSource.LevelStorageAccess storageAccess = getStorageAccess(server);
        Executor executor = getExecutor(server);
        if (storageAccess == null || executor == null) {
            throw new IllegalStateException("Unable to access MinecraftServer storageSource/executor for dynamic domain dimension");
        }

        Registry<DimensionType> dimTypeRegistry = server.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE);
        Holder<DimensionType> dimType = dimTypeRegistry.getHolder(DOMAIN_DIM_TYPE)
                .<Holder<DimensionType>>map(h -> h)
                .orElseGet(() -> server.overworld().dimensionTypeRegistration());

        Registry<Biome> biomeRegistry = server.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> voidBiome = biomeRegistry.getHolder(Biomes.THE_VOID)
                .orElseGet(() -> biomeRegistry.getHolderOrThrow(Biomes.PLAINS));

        FlatLevelGeneratorSettings flatSettings = new FlatLevelGeneratorSettings(
                Optional.of(HolderSet.direct()),
                voidBiome,
                List.of());
        flatSettings.updateLayers();
        FlatLevelSource chunkGenerator = new FlatLevelSource(flatSettings);
        LevelStem stem = new LevelStem(dimType, chunkGenerator);

        DerivedLevelData derivedData = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());
        long biomeZoomSeed = BiomeManager.obfuscateSeed(server.getWorldData().worldGenOptions().seed());

        ServerLevel level = new ServerLevel(
                server,
                executor,
                storageAccess,
                derivedData,
                levelKey,
                stem,
                NO_OP_PROGRESS,
                false,
                biomeZoomSeed,
                List.of(),
                false,
                server.overworld().getRandomSequences());

        Map<ResourceKey<Level>, ServerLevel> worlds = server.forgeGetWorldMap();
        worlds.put(levelKey, level);
        server.markWorldsDirty();
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        SimCreativeMod.LOGGER.info("已创建临时秘境维度: {}", loc);
        return level;
    }

    /**
     * Completely evacuates any stray players, discards all entities, unloads the dynamic ServerLevel,
     * removes it from MinecraftServer, and deletes its directory on disk.
     */
    public static void destroyAndUnload(MinecraftServer server, ResourceKey<Level> levelKey) {
        if (server == null || !isDomainDimension(levelKey)) return;
        Map<ResourceKey<Level>, ServerLevel> worlds = server.forgeGetWorldMap();
        ServerLevel level = worlds.get(levelKey);
        if (level != null) {
            // 1. Evacuate any remaining players to Overworld spawn as a safety net
            ServerLevel overworld = server.overworld();
            List<ServerPlayer> remaining = new ArrayList<>(level.players());
            for (ServerPlayer sp : remaining) {
                var spawn = overworld.getSharedSpawnPos();
                sp.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0F, 0.0F);
            }

            // 2. Discard all non-player entities
            List<Entity> toDiscard = new ArrayList<>();
            level.getAllEntities().forEach(entity -> {
                if (!(entity instanceof ServerPlayer)) {
                    toDiscard.add(entity);
                }
            });
            for (Entity entity : toDiscard) {
                entity.discard();
            }

            // 3. Unforce all forced chunks
            for (long chunkLong : level.getForcedChunks().toLongArray()) {
                ChunkPos cp = new ChunkPos(chunkLong);
                level.setChunkForced(cp.x, cp.z, false);
            }

            // 4. Notify listeners, remove from server map, and close level IO handles
            NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level));
            worlds.remove(levelKey);
            server.markWorldsDirty();
            try {
                level.close();
            } catch (IOException e) {
                SimCreativeMod.LOGGER.warn("关闭秘境维度 {} 时出现 IO 异常: {}", levelKey.location(), e.toString());
            }
        }

        // 5. Delete the ephemeral dimension directory on disk so the world save never bloats
        LevelStorageSource.LevelStorageAccess storageAccess = getStorageAccess(server);
        if (storageAccess != null) {
            Path dimPath = storageAccess.getDimensionPath(levelKey);
            deleteDirectoryQuietly(dimPath);
        }
        SimCreativeMod.LOGGER.info("已彻底清空并卸载秘境维度: {}", levelKey.location());
    }

    /** Called on server startup to remove any orphaned domain_inst_* folders left behind after an unclean shutdown. */
    public static void cleanupOrphanDimensions(MinecraftServer server) {
        LevelStorageSource.LevelStorageAccess storageAccess = getStorageAccess(server);
        if (storageAccess == null) return;
        Path simDimRoot = storageAccess.getWorldDir().resolve("dimensions").resolve(SimCreativeMod.MODID);
        if (!Files.isDirectory(simDimRoot)) return;
        int removed = 0;
        try (Stream<Path> entries = Files.list(simDimRoot)) {
            for (Path child : entries.toList()) {
                String name = child.getFileName().toString();
                if (name.startsWith(INSTANCE_PATH_PREFIX) && Files.isDirectory(child)) {
                    if (deleteDirectoryQuietly(child)) removed++;
                }
            }
        } catch (IOException e) {
            SimCreativeMod.LOGGER.warn("扫描残留秘境维度目录失败: {}", e.toString());
        }
        if (removed > 0) {
            SimCreativeMod.LOGGER.info("启动清理：已移除 {} 个异常残留的临时秘境维度目录", removed);
        }
    }

    private static boolean deleteDirectoryQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) return false;
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.deleteIfExists(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path d, IOException exc) throws IOException {
                    Files.deleteIfExists(d);
                    return FileVisitResult.CONTINUE;
                }
            });
            return true;
        } catch (IOException e) {
            SimCreativeMod.LOGGER.warn("删除临时秘境目录 {} 失败: {}", dir, e.toString());
            return false;
        }
    }

    private static LevelStorageSource.LevelStorageAccess getStorageAccess(MinecraftServer server) {
        if (storageAccessField == null) {
            storageAccessField = findFieldByType(MinecraftServer.class, LevelStorageSource.LevelStorageAccess.class);
        }
        if (storageAccessField == null) return null;
        try {
            return (LevelStorageSource.LevelStorageAccess) storageAccessField.get(server);
        } catch (IllegalAccessException e) {
            SimCreativeMod.LOGGER.error("读取 MinecraftServer.storageSource 失败: {}", e.toString());
            return null;
        }
    }

    private static Executor getExecutor(MinecraftServer server) {
        if (executorField == null) {
            executorField = findFieldByType(MinecraftServer.class, Executor.class);
        }
        if (executorField == null) return server;
        try {
            Executor ex = (Executor) executorField.get(server);
            return ex != null ? ex : server;
        } catch (IllegalAccessException e) {
            return server;
        }
    }

    private static Field findFieldByType(Class<?> owner, Class<?> targetType) {
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (targetType.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    return f;
                }
            }
        }
        return null;
    }
}
