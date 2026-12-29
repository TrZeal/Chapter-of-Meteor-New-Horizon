package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import dev.simcreative.SimCreativeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Generates the four arena archetypes inside a freshly created ephemeral domain ServerLevel:
 * 1. VOID_CIRCLE: Genshin-style huge circular arena floating in the void with full barrier walls.
 * 2. VAST_OCEAN: 144x56x144 deep ocean arena for The Leviathan & Hullbreaker with barrier box.
 * 3. PARKOUR_PLATFORM: Large base deck + spiral stone parkour ascent to a top dojo arena for Sculptor.
 * 4. NATIVE_STRUCTURE: Runtime-loaded native boss structure (.nbt from installed mods) enclosed by barrier walls.
 */
public final class DomainArenaBuilder {
    public static final int BASE_Y = 64;

    private DomainArenaBuilder() { }

    public record ArenaLayout(
            DomainConfig.ArenaType type,
            Vec3 playerSpawn,
            float spawnYaw,
            BlockPos pylonPos,
            BlockPos rewardChestPos,
            int minX, int maxX,
            int minY, int maxY,
            int minZ, int maxZ,
            int circleRadius,
            boolean circularBounds
    ) {
        public Vec3 clampInside(Vec3 pos) {
            double y = Math.max(minY + 0.5, Math.min(maxY - 2.0, pos.y));
            if (circularBounds) {
                double maxR = Math.max(4.0, circleRadius - 1.5);
                double distSq = pos.x * pos.x + pos.z * pos.z;
                if (distSq > maxR * maxR) {
                    double scale = maxR / Math.sqrt(distSq);
                    return new Vec3(pos.x * scale, y, pos.z * scale);
                }
                return new Vec3(pos.x, y, pos.z);
            }
            double x = Math.max(minX + 1.5, Math.min(maxX - 1.5, pos.x));
            double z = Math.max(minZ + 1.5, Math.min(maxZ - 1.5, pos.z));
            return new Vec3(x, y, z);
        }

        public boolean isOutOfBounds(Vec3 pos) {
            if (pos.y < minY - 0.5 || pos.y > maxY - 0.5) return true;
            if (circularBounds) {
                double maxR = circleRadius - 0.6;
                return pos.x * pos.x + pos.z * pos.z > maxR * maxR;
            }
            return pos.x < minX + 0.6 || pos.x > maxX - 0.6 || pos.z < minZ + 0.6 || pos.z > maxZ - 0.6;
        }
    }

    public static ArenaLayout build(ServerLevel level, DomainConfig.DomainDefinition def) {
        DomainConfig.ArenaType type = def != null && def.arena_type != null
                ? def.arena_type : DomainConfig.ArenaType.VOID_CIRCLE;
        return switch (type) {
            case VAST_OCEAN -> buildVastOcean(level, def);
            case PARKOUR_PLATFORM -> buildParkourPlatform(level, def);
            case NATIVE_STRUCTURE, VOID_CIRCLE -> buildVoidCircle(level, def);
        };
    }

    /**
     * 1. Giant spherical crater bowl arena floating in the void, with a flat central fighting floor,
     * sweeping hemispherical stepped bowl walls, visible translucent skylight roof, and airtight barrier enclosure.
     */
    private static ArenaLayout buildVoidCircle(ServerLevel level, DomainConfig.DomainDefinition def) {
        int radius = Math.max(28, Math.min(56, def != null ? def.arena_radius : DomainConfig.settings().default_circle_radius));
        int bowlDepth = Math.max(18, Math.min(30, radius * 3 / 5)); // e.g. 25 blocks deep for radius 42
        int flatRadius = Math.max(10, radius / 3);                  // flat central battle circle
        int headroom = Math.max(22, Math.min(40, (def != null ? def.arena_height : 48) - bowlDepth + 16));
        int rimY = BASE_Y + bowlDepth;
        int ceilingY = rimY + headroom;
        Palette p = paletteFor(def != null ? def.floor_palette : "astral");

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int rSq = radius * radius;
        int outerWallSq = (radius + 2) * (radius + 2);
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();

        // Precompute bowl surface Y per column so steep outer rim columns are seamlessly stitched (zero gaps)
        int span = radius * 2 + 1;
        int[][] surfaceY = new int[span][span];
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                double dist = Math.sqrt(x * x + z * z);
                if (dist > radius) {
                    surfaceY[x + radius][z + radius] = -1;
                } else if (dist <= flatRadius) {
                    surfaceY[x + radius][z + radius] = BASE_Y;
                } else {
                    double t = Math.min(1.0, (dist - flatRadius) / (double) Math.max(1, radius - flatRadius));
                    // True spherical bowl curve: gentle slope near center, sweeping steep wall toward the rim
                    int rise = (int) Math.round(bowlDepth * (1.0 - Math.sqrt(Math.max(0.0, 1.0 - t * t))));
                    surfaceY[x + radius][z + radius] = BASE_Y + rise;
                }
            }
        }

        // Build the giant spherical bowl shell + concentric rings + outer barrier wall + visible dome/skylight roof
        for (int x = -radius - 2; x <= radius + 2; x++) {
            for (int z = -radius - 2; z <= radius + 2; z++) {
                int dSq = x * x + z * z;
                if (dSq <= rSq) {
                    int sy = surfaceY[x + radius][z + radius];
                    // Stitch down to the lowest neighbor's Y - 1 so steep bowl rings never show diagonal void gaps
                    int minNeighborY = sy;
                    for (int nx = -1; nx <= 1; nx++) {
                        for (int nz = -1; nz <= 1; nz++) {
                            int ix = x + nx + radius;
                            int iz = z + nz + radius;
                            if (ix >= 0 && ix < span && iz >= 0 && iz < span) {
                                int ny = surfaceY[ix][iz];
                                if (ny >= 0 && ny < minNeighborY) minNeighborY = ny;
                            }
                        }
                    }
                    int bottomFillY = Math.min(sy - 1, minNeighborY - 1);

                    boolean centerHub = dSq <= 16;
                    boolean flatRim = dSq >= (flatRadius - 1) * (flatRadius - 1) && dSq <= flatRadius * flatRadius;
                    boolean bowlRim = sy >= rimY - 1;
                    boolean axis = Math.abs(x) <= 1 || Math.abs(z) <= 1;
                    boolean lightNode = (flatRim && (Math.abs(x) <= 1 || Math.abs(z) <= 1 || Math.abs(Math.abs(x) - Math.abs(z)) <= 1))
                            || (sy > BASE_Y && (sy - BASE_Y) % 6 == 0 && (Math.abs(x) == 0 || Math.abs(z) == 0 || Math.abs(x) == Math.abs(z)));

                    BlockState topState;
                    if (lightNode) {
                        level.setBlock(cursor.set(x, sy - 1, z), lantern, Block.UPDATE_CLIENTS);
                        topState = p.accentGlass;
                    } else if (centerHub || flatRim || bowlRim) {
                        topState = ((x + z) & 1) == 0 ? p.trim : p.secondary;
                    } else if (axis || ((sy - BASE_Y) & 3) == 0) {
                        topState = p.secondary;
                    } else {
                        int hash = Math.floorMod(x * 31 + z * 17 + sy * 13, 11);
                        topState = (hash == 0) ? p.trim : (hash <= 3 ? p.secondary : p.primary);
                    }

                    level.setBlock(cursor.set(x, sy, z), topState, Block.UPDATE_CLIENTS);
                    for (int y = bottomFillY; y < sy; y++) {
                        if (!(lightNode && y == sy - 1)) {
                            level.setBlock(cursor.set(x, y, z), p.base, Block.UPDATE_CLIENTS);
                        }
                    }

                    // Visible translucent skylight roof + gilded ribs + airtight barrier cap on top
                    boolean roofRim = dSq >= (radius - 2) * (radius - 2);
                    boolean oculusRing = dSq >= 36 && dSq <= 64;
                    boolean rib = Math.abs(x) <= 1 || Math.abs(z) <= 1 || Math.abs(Math.abs(x) - Math.abs(z)) <= 1;
                    boolean roofLight = (oculusRing && (Math.abs(x) <= 1 || Math.abs(z) <= 1))
                            || (roofRim && (Math.abs(x) == 0 || Math.abs(z) == 0));

                    BlockState roofState;
                    if (roofLight) {
                        roofState = lantern;
                    } else if (roofRim || oculusRing) {
                        roofState = ((x + z) & 1) == 0 ? p.trim : p.secondary;
                    } else if (rib) {
                        roofState = p.secondary;
                    } else {
                        roofState = p.accentGlass;
                    }
                    level.setBlock(cursor.set(x, ceilingY, z), roofState, Block.UPDATE_CLIENTS);
                    level.setBlock(cursor.set(x, ceilingY + 1, z), barrier, Block.UPDATE_CLIENTS);
                } else if (dSq <= outerWallSq) {
                    // Airtight outer barrier cylinder from rim up to ceiling + cap (zero rim gap)
                    for (int y = rimY; y <= ceilingY + 1; y++) {
                        level.setBlock(cursor.set(x, y, z), barrier, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // 8 perimeter rim pillars rising from the bowl lip up to the skylight roof
        int pillarR = radius - 1;
        int pillarH = Math.max(6, ceilingY - rimY - 1);
        for (int i = 0; i < 8; i++) {
            double angle = i * (Math.PI / 4.0);
            int px = (int) Math.round(Math.cos(angle) * pillarR);
            int pz = (int) Math.round(Math.sin(angle) * pillarR);
            buildOrnamentalPillar(level, px, rimY + 1, pz, pillarH, p);
        }

        // Central activation pylon on the flat bottom dais
        BlockPos pylonPos = new BlockPos(0, BASE_Y + 1, 0);
        placePylon(level, pylonPos, Direction.SOUTH);

        int spawnZ = Math.max(6, flatRadius - 3);
        return new ArenaLayout(
                DomainConfig.ArenaType.VOID_CIRCLE,
                new Vec3(0.5, BASE_Y + 1.0, spawnZ + 0.5),
                180.0F,
                pylonPos,
                pylonPos,
                -radius, radius,
                BASE_Y, ceilingY,
                -radius, radius,
                radius,
                true
        );
    }

    /**
     * 2. Spherical deep-sea bowl arena for aquatic bosses (The Leviathan & Hullbreaker):
     * curved hemispherical seabed filled with deep ocean water, surface staging dock,
     * visible prismarine skylight roof, and airtight circular barrier enclosure.
     */
    private static ArenaLayout buildVastOcean(ServerLevel level, DomainConfig.DomainDefinition def) {
        int radius = Math.max(34, Math.min(54, def != null && def.arena_radius >= 34 && def.arena_radius <= 54
                ? def.arena_radius : DomainConfig.settings().ocean_half_size));
        int flatRadius = Math.max(12, radius * 2 / 5);
        int seaFloorY = 38;
        int bowlRise = 26;
        int rimY = seaFloorY + bowlRise;       // 64
        int waterTopY = rimY + 8;              // 72 (deepest center = 34 blocks water; bowl rim = 8 blocks water)
        int ceilingY = waterTopY + Math.max(6, DomainConfig.settings().ocean_air_headroom); // 80

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState floorDark = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState floorSlate = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState floorPrism = Blocks.PRISMARINE_BRICKS.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState glass = Blocks.BLUE_STAINED_GLASS.defaultBlockState();
        BlockState barrier = Blocks.BARRIER.defaultBlockState();

        int rSq = radius * radius;
        int outerWallSq = (radius + 2) * (radius + 2);
        int span = radius * 2 + 1;
        int[][] seabedY = new int[span][span];

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                double dist = Math.sqrt(x * x + z * z);
                if (dist > radius) {
                    seabedY[x + radius][z + radius] = -1;
                } else if (dist <= flatRadius) {
                    seabedY[x + radius][z + radius] = seaFloorY;
                } else {
                    double t = Math.min(1.0, (dist - flatRadius) / (double) Math.max(1, radius - flatRadius));
                    int rise = (int) Math.round(bowlRise * (1.0 - Math.sqrt(Math.max(0.0, 1.0 - t * t))));
                    seabedY[x + radius][z + radius] = seaFloorY + rise;
                }
            }
        }

        // Build curved spherical seabed + water fill + visible ocean skylight roof + airtight barrier cylinder
        for (int x = -radius - 2; x <= radius + 2; x++) {
            for (int z = -radius - 2; z <= radius + 2; z++) {
                int dSq = x * x + z * z;
                if (dSq <= rSq) {
                    int sy = seabedY[x + radius][z + radius];
                    int minNeighborY = sy;
                    for (int nx = -1; nx <= 1; nx++) {
                        for (int nz = -1; nz <= 1; nz++) {
                            int ix = x + nx + radius;
                            int iz = z + nz + radius;
                            if (ix >= 0 && ix < span && iz >= 0 && iz < span) {
                                int ny = seabedY[ix][iz];
                                if (ny >= 0 && ny < minNeighborY) minNeighborY = ny;
                            }
                        }
                    }
                    int bottomFillY = Math.min(sy - 1, minNeighborY - 1);

                    boolean lanternNode = (Math.floorMod(x, 12) == 0 && Math.floorMod(z, 12) == 0)
                            || (sy > seaFloorY && (sy - seaFloorY) % 8 == 0 && (Math.abs(x) == 0 || Math.abs(z) == 0));
                    BlockState topFloor = lanternNode ? seaLantern
                            : (((x + z) & 3) == 0 ? floorDark : (((sy - seaFloorY) & 3) == 0 ? floorPrism : floorSlate));
                    level.setBlock(cursor.set(x, sy, z), topFloor, Block.UPDATE_CLIENTS);
                    for (int y = bottomFillY; y < sy; y++) {
                        level.setBlock(cursor.set(x, y, z), floorSlate, Block.UPDATE_CLIENTS);
                    }
                    // Fill water cleanly from seabed + 1 up to waterTopY
                    for (int y = sy + 1; y <= waterTopY; y++) {
                        level.setBlock(cursor.set(x, y, z), water, Block.UPDATE_CLIENTS);
                    }
                    // Visible skylight roof + airtight barrier cap
                    boolean roofRim = dSq >= (radius - 2) * (radius - 2);
                    boolean roofRib = Math.abs(x) <= 1 || Math.abs(z) <= 1;
                    boolean roofLight = roofRim && (Math.abs(x) == 0 || Math.abs(z) == 0);
                    BlockState roof = roofLight ? seaLantern : (roofRim || roofRib ? floorDark : glass);
                    level.setBlock(cursor.set(x, ceilingY, z), roof, Block.UPDATE_CLIENTS);
                    level.setBlock(cursor.set(x, ceilingY + 1, z), barrier, Block.UPDATE_CLIENTS);
                } else if (dSq <= outerWallSq) {
                    // Airtight barrier wall enclosing water sides from rimY up to ceiling cap
                    for (int y = rimY; y <= ceilingY + 1; y++) {
                        level.setBlock(cursor.set(x, y, z), barrier, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // 6 underwater ruined prismarine pillars arranged around the deep inner basin
        int pillarR = Math.max(14, flatRadius + 4);
        for (int i = 0; i < 6; i++) {
            double angle = i * (Math.PI / 3.0);
            int px = (int) Math.round(Math.cos(angle) * pillarR);
            int pz = (int) Math.round(Math.sin(angle) * pillarR);
            int baseY = seabedY[px + radius][pz + radius];
            if (baseY > 0) {
                for (int y = baseY + 1; y <= baseY + 11; y++) {
                    level.setBlock(cursor.set(px, y, pz), floorPrism, Block.UPDATE_CLIENTS);
                }
                level.setBlock(cursor.set(px, baseY + 12, pz), seaLantern, Block.UPDATE_CLIENTS);
            }
        }

        // Floating surface staging dock near south inner rim so players enter above water right in front of the pylon
        int dockZ = Math.max(16, radius - 16);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz <= 18) {
                    BlockState dockState = (Math.abs(dx) == 4 || Math.abs(dz) == 4)
                            ? floorDark : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    level.setBlock(cursor.set(dx, waterTopY, dockZ + dz), dockState, Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(cursor.set(0, waterTopY, dockZ), seaLantern, Block.UPDATE_CLIENTS);

        BlockPos pylonPos = new BlockPos(0, waterTopY + 1, dockZ - 3);
        placePylon(level, pylonPos, Direction.SOUTH);

        return new ArenaLayout(
                DomainConfig.ArenaType.VAST_OCEAN,
                new Vec3(0.5, waterTopY + 1.0, dockZ + 2.5),
                180.0F,
                pylonPos,
                pylonPos,
                -radius, radius,
                seaFloorY, ceilingY,
                -radius, radius,
                radius,
                true
        );
    }

    /** 3. Parkour climbing platform arena (Sculptor / 通臂大师): large safety deck + ascending spiral platforms to top dojo. */
    private static ArenaLayout buildParkourPlatform(ServerLevel level, DomainConfig.DomainDefinition def) {
        int radius = Math.max(28, Math.min(48, def != null ? def.arena_radius : 36));
        int height = Math.max(56, Math.min(84, def != null ? def.arena_height : 64));
        DomainConfig.DomainDefinition baseDef = new DomainConfig.DomainDefinition();
        baseDef.arena_radius = radius;
        baseDef.arena_height = height;
        baseDef.floor_palette = def != null ? def.floor_palette : "jade";

        // Build full circular base deck + barrier cylinder + ceiling first
        ArenaLayout base = buildVoidCircle(level, baseDef);
        Palette p = paletteFor(baseDef.floor_palette);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        // Remove the ground activation sword; we'll place it at the top dojo platform
        DomainBlocks.DomainPylonBlock.removeSwordWithProxies(level, base.pylonPos());

        // Spiral ascending parkour ledges rising inside the spherical bowl from Y=66 up to Y=92
        int topY = BASE_Y + 28;
        int steps = 16;
        double trackRadius = Math.max(13.0, radius * 0.50);
        for (int i = 0; i < steps; i++) {
            double frac = (double) i / (steps - 1);
            double angle = Math.PI * 0.5 + frac * Math.PI * 2.25;
            int py = BASE_Y + 2 + (int) Math.round(frac * (topY - BASE_Y - 3));
            int cx = (int) Math.round(Math.cos(angle) * trackRadius);
            int cz = (int) Math.round(Math.sin(angle) * trackRadius);
            int padR = (i % 4 == 0) ? 3 : 2;
            for (int dx = -padR; dx <= padR; dx++) {
                for (int dz = -padR; dz <= padR; dz++) {
                    if (dx * dx + dz * dz <= padR * padR + 1) {
                        boolean center = dx == 0 && dz == 0;
                        level.setBlock(cursor.set(cx + dx, py, cz + dz),
                                center ? p.trim : p.primary, Block.UPDATE_CLIENTS);
                        level.setBlock(cursor.set(cx + dx, py - 1, cz + dz),
                                center ? Blocks.SEA_LANTERN.defaultBlockState() : p.base, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // Grand elevated top dojo platform at Y = BASE_Y + 28 (radius 18)
        int topRadius = Math.min(18, radius - 12);
        for (int x = -topRadius; x <= topRadius; x++) {
            for (int z = -topRadius; z <= topRadius; z++) {
                int dSq = x * x + z * z;
                if (dSq <= topRadius * topRadius) {
                    boolean rim = dSq >= (topRadius - 1) * (topRadius - 1);
                    boolean light = dSq <= 16 && (Math.abs(x) == 3 || Math.abs(z) == 3);
                    BlockState top = light ? p.accentGlass : (rim ? p.trim : p.primary);
                    level.setBlock(cursor.set(x, topY, z), top, Block.UPDATE_CLIENTS);
                    level.setBlock(cursor.set(x, topY - 1, z),
                            light ? Blocks.SEA_LANTERN.defaultBlockState() : p.base, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Central support column connecting base deck to top dojo
        for (int y = BASE_Y + 1; y < topY - 1; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    level.setBlock(cursor.set(dx, y, dz),
                            (y % 4 == 0) ? p.trim : p.base, Block.UPDATE_CLIENTS);
                }
            }
        }

        BlockPos topPylon = new BlockPos(0, topY + 1, 0);
        placePylon(level, topPylon, Direction.SOUTH);

        return new ArenaLayout(
                DomainConfig.ArenaType.PARKOUR_PLATFORM,
                base.playerSpawn(),
                180.0F,
                topPylon,
                topPylon,
                base.minX(), base.maxX(),
                base.minY(), base.maxY(),
                base.minZ(), base.maxZ(),
                radius,
                true
        );
    }

    /**
     * 4. Dual-mode native Boss structure placement:
     * - First attempts full multi-piece worldgen Structure generation (Cataclysm burning_arena, acropolis,
     *   frosted_prison, cursed_pyramid, ruined_citadel, soul_black_smith, ancient_factory, Mowzie structures);
     * - Falls back to single .nbt StructureTemplateManager lookup;
     * - Gracefully falls back to themed Astral Crater (VOID_CIRCLE) if neither resolves.
     */
    private static ArenaLayout buildNativeStructure(ServerLevel level, DomainConfig.DomainDefinition def) {
        String rawId = def != null ? def.structure_template : "";
        ResourceLocation targetId = rawId == null || rawId.isBlank() ? null : ResourceLocation.tryParse(rawId.trim());
        if (targetId == null) {
            return buildVoidCircle(level, def);
        }

        // Mode A: Full worldgen Structure registry placement (exact engine used by /place structure)
        try {
            Registry<Structure> structReg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            Structure structure = structReg.get(targetId);
            if (structure != null) {
                ChunkGenerator gen = level.getChunkSource().getGenerator();
                StructureStart start = structure.generate(
                        level.registryAccess(),
                        gen,
                        gen.getBiomeSource(),
                        level.getChunkSource().randomState(),
                        level.getStructureManager(),
                        42L,
                        new ChunkPos(0, 0),
                        0,
                        level,
                        biome -> true);
                if (start != null && start.isValid()) {
                    BoundingBox bb = start.getBoundingBox();
                    int spanX = bb.getXSpan();
                    int spanZ = bb.getZSpan();
                    if (spanX > 0 && spanZ > 0 && spanX <= 192 && spanZ <= 192) {
                        int minCx = SectionPos.blockToSectionCoord(bb.minX());
                        int maxCx = SectionPos.blockToSectionCoord(bb.maxX());
                        int minCz = SectionPos.blockToSectionCoord(bb.minZ());
                        int maxCz = SectionPos.blockToSectionCoord(bb.maxZ());
                        RandomSource rng = RandomSource.create(42L);
                        for (int cx = minCx; cx <= maxCx; cx++) {
                            for (int cz = minCz; cz <= maxCz; cz++) {
                                level.getChunk(cx, cz);
                                BoundingBox chunkBox = new BoundingBox(
                                        cx << 4, level.getMinBuildHeight(), cz << 4,
                                        (cx << 4) + 15, level.getMaxBuildHeight() - 1, (cz << 4) + 15);
                                start.placeInChunk(level, level.structureManager(), gen, rng, chunkBox, new ChunkPos(cx, cz));
                            }
                        }

                        // Remove any ambient mobs/bosses baked into the structure so our wave engine owns spawns cleanly
                        AABB purgeBox = new AABB(bb.minX() - 4, bb.minY() - 4, bb.minZ() - 4,
                                bb.maxX() + 4, bb.maxY() + 8, bb.maxZ() + 4);
                        List<Entity> stray = new ArrayList<>(level.getEntitiesOfClass(Entity.class, purgeBox, e -> !(e instanceof Player)));
                        for (Entity e : stray) e.discard();

                        return encloseAndFinalizeStructure(level,
                                bb.minX() - 1, bb.maxX() + 1,
                                Math.max(level.getMinBuildHeight() + 2, bb.minY()),
                                Math.min(level.getMaxBuildHeight() - 4, bb.maxY() + 14),
                                bb.minZ() - 1, bb.maxZ() + 1);
                    }
                }
            }
        } catch (Throwable t) {
            SimCreativeMod.LOGGER.warn("秘境 {} 原生世界结构 {} 生成回退: {}",
                    def != null ? def.id : "?", targetId, t.toString());
        }

        // Mode B: Single .nbt StructureTemplate lookup
        Optional<StructureTemplate> templateOpt = level.getStructureManager().get(targetId);
        if (templateOpt.isEmpty()) {
            SimCreativeMod.LOGGER.warn("秘境 {} 未找到原生结构模板 '{}'，自动回退至同主题星陨穹庭。",
                    def != null ? def.id : "?", rawId);
            return buildVoidCircle(level, def);
        }

        StructureTemplate template = templateOpt.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return buildVoidCircle(level, def);
        }

        int halfX = size.getX() / 2;
        int halfZ = size.getZ() / 2;
        BlockPos origin = new BlockPos(-halfX, BASE_Y, -halfZ);
        StructurePlaceSettings placeSettings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(true);

        template.placeInWorld(level, origin, origin, placeSettings, RandomSource.create(42L), Block.UPDATE_CLIENTS);

        return encloseAndFinalizeStructure(level,
                origin.getX() - 1, origin.getX() + size.getX(),
                origin.getY(), origin.getY() + Math.max(size.getY() + 12, 32),
                origin.getZ() - 1, origin.getZ() + size.getZ());
    }

    private static ArenaLayout encloseAndFinalizeStructure(ServerLevel level,
                                                           int minX, int maxX,
                                                           int minY, int maxY,
                                                           int minZ, int maxZ) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                setBarrierIfAir(level, cursor.set(x, y, minZ), barrier);
                setBarrierIfAir(level, cursor.set(x, y, maxZ), barrier);
            }
        }
        for (int z = minZ; z <= maxZ; z++) {
            for (int y = minY; y <= maxY; y++) {
                setBarrierIfAir(level, cursor.set(minX, y, z), barrier);
                setBarrierIfAir(level, cursor.set(maxX, y, z), barrier);
            }
        }
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                setBarrierIfAir(level, cursor.set(x, maxY, z), barrier);
                if (level.getBlockState(cursor.set(x, minY - 1, z)).isAir()) {
                    level.setBlock(cursor, barrier, Block.UPDATE_CLIENTS);
                }
            }
        }

        // Remove any structure-baked Boss Respawners, summon altars, or mob spawners so waves own the arena cleanly
        purgeBossSpawnerBlocks(level, minX, maxX, minY, maxY, minZ, maxZ);

        int centerX = (minX + maxX) / 2;
        int centerZ = (minZ + maxZ) / 2;
        BlockPos pylonPos = findSafeFloorSpot(level, centerX, centerZ, minY + 1, maxY - 4);
        placePylon(level, pylonPos, Direction.SOUTH);

        int spawnZ = Math.min(maxZ - 4, Math.max(pylonPos.getZ() + 4, centerZ + (maxZ - minZ) / 4));
        BlockPos spawnPos = findSafeFloorSpot(level, centerX, spawnZ, minY + 1, maxY - 4);

        return new ArenaLayout(
                DomainConfig.ArenaType.NATIVE_STRUCTURE,
                new Vec3(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5),
                180.0F,
                pylonPos,
                pylonPos,
                minX, maxX,
                minY, maxY,
                minZ, maxZ,
                Math.max((maxX - minX) / 2, (maxZ - minZ) / 2),
                false
        );
    }

    private static void setBarrierIfAir(ServerLevel level, BlockPos pos, BlockState barrier) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, barrier, Block.UPDATE_CLIENTS);
        }
    }

    /** Returns true for native boss respawner cages, mob-dropped loot chests/vaults/skulls, or spawners forbidden in domains. */
    public static boolean isForbiddenBossSpawnerBlock(BlockState state) {
        if (state == null || state.isAir()) return false;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null) return false;
        String ns = id.getNamespace();
        String path = id.getPath();
        if ("cataclysm".equals(ns)) {
            return path.contains("boss_respawn")
                    || path.startsWith("altar_of_")
                    || "cursed_tombstone".equals(path);
        }
        if ("goety".equals(ns)) {
            return "lofty_chest".equals(path)
                    || "void_vault".equals(path)
                    || "void_spawner".equals(path)
                    || "shade_gravestone".equals(path)
                    || path.endsWith("_chest")
                    || path.endsWith("_vault")
                    || path.endsWith("_urn")
                    || path.contains("golem_skull")
                    || path.contains("monstrosity_head");
        }
        if ("irons_spellbooks".equals(ns)) {
            return "bone_vault".equals(path) || "cinderous_vault".equals(path);
        }
        if ("minecraft".equals(ns)) {
            return "spawner".equals(path) || "trial_spawner".equals(path) || "vault".equals(path);
        }
        return path.contains("boss_respawn")
                || path.contains("lofty_chest")
                || path.contains("loot_chest")
                || path.contains("treasure_chest")
                || path.contains("reward_chest");
    }

    /** Returns true if pos is the single authorized central Lootr reward chest of an active domain in LOOTING state. */
    public static boolean isAuthorizedRewardChest(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl) || pos == null) return false;
        DomainInstance inst = DomainManager.getByLevel(sl);
        return inst != null && inst.state() == DomainInstance.State.LOOTING && pos.equals(inst.rewardChestPos());
    }

    /**
     * Context-aware domain block guard used by DomainBlockGuardMixin and runtime cleanup:
     * blocks all forbidden boss spawner / mob death loot chest / trophy blocks as well as any
     * unauthorized Lootr container outside the single victory chest at DomainInstance.rewardChestPos().
     */
    public static boolean isForbiddenDomainDropBlock(Level level, BlockPos pos, BlockState state) {
        if (state == null || state.isAir()) return false;
        if (isForbiddenBossSpawnerBlock(state)) return true;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id != null && "lootr".equals(id.getNamespace())) {
            return !isAuthorizedRewardChest(level, pos);
        }
        return false;
    }

    /** Returns true if a placed block entity is an unauthorized loot-table container inside a domain. */
    public static boolean isUnauthorizedLootContainer(Level level, BlockPos pos) {
        if (level == null || pos == null || isAuthorizedRewardChest(level, pos)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof RandomizableContainer rc && rc.getLootTable() != null;
    }

    /** Strips any structure-baked boss respawners / summon altars / spawners within a bounding box. */
    public static void purgeBossSpawnerBlocks(ServerLevel level,
                                              int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    BlockState st = level.getBlockState(cursor.set(x, y, z));
                    if (isForbiddenBossSpawnerBlock(st)) {
                        level.removeBlockEntity(cursor);
                        level.setBlock(cursor, air, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    /** Removes any dynamically placed Boss Respawner cage, mob loot chest, or unauthorized loot container near a spot. */
    public static void purgeBossRespawnersNear(ServerLevel level, BlockPos center,
                                               int radiusXZ, int radiusY, boolean underwater) {
        if (level == null || center == null) return;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState fill = underwater ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - radiusY);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + radiusY);
        for (int dx = -radiusXZ; dx <= radiusXZ; dx++) {
            for (int dz = -radiusXZ; dz <= radiusXZ; dz++) {
                for (int y = minY; y <= maxY; y++) {
                    cursor.set(center.getX() + dx, y, center.getZ() + dz);
                    BlockState st = level.getBlockState(cursor);
                    if (isForbiddenDomainDropBlock(level, cursor, st) || isUnauthorizedLootContainer(level, cursor)) {
                        BlockEntity be = level.getBlockEntity(cursor);
                        if (be instanceof RandomizableContainer rc) {
                            rc.setLootTable(null);
                        }
                        level.removeBlockEntity(cursor);
                        level.setBlock(cursor, fill, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private static BlockPos findSafeFloorSpot(ServerLevel level, int x, int z, int minY, int maxY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = minY + 1; y <= maxY - 2; y++) {
            BlockState below = level.getBlockState(pos.set(x, y - 1, z));
            BlockState at = level.getBlockState(pos.set(x, y, z));
            BlockState above = level.getBlockState(pos.set(x, y + 1, z));
            if (!below.isAir() && below.blocksMotion() && at.isAir() && above.isAir()) {
                return new BlockPos(x, y, z);
            }
        }
        // Guarantee a small solid landing pad if the template has an open pit at (x, z)
        int fallbackY = minY + 2;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(pos.set(x + dx, fallbackY - 1, z + dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(pos.set(x + dx, fallbackY, z + dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(pos.set(x + dx, fallbackY + 1, z + dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return new BlockPos(x, fallbackY, z);
    }

    private static void buildOrnamentalPillar(ServerLevel level, int x, int startY, int z, int height, Palette p) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < height; i++) {
            BlockState state = (i == 0 || i == height - 1) ? p.trim
                    : ((i % 8 == 6) ? Blocks.SEA_LANTERN.defaultBlockState() : p.secondary);
            level.setBlock(cursor.set(x, startY + i, z), state, Block.UPDATE_CLIENTS);
        }
    }

    private static void placePylon(ServerLevel level, BlockPos pos, Direction facing) {
        DomainBlocks.DomainPylonBlock.placeSwordWithProxies(level, pos, facing);
    }

    private record Palette(BlockState primary, BlockState secondary, BlockState trim, BlockState base, BlockState accentGlass) { }

    private static Palette paletteFor(String key) {
        if (key == null) key = "astral";
        return switch (key.toLowerCase()) {
            case "crimson" -> new Palette(
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                    Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
                    Blocks.GILDED_BLACKSTONE.defaultBlockState(),
                    Blocks.BLACKSTONE.defaultBlockState(),
                    Blocks.RED_STAINED_GLASS.defaultBlockState());
            case "ember" -> new Palette(
                    Blocks.RED_NETHER_BRICKS.defaultBlockState(),
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                    Blocks.GOLD_BLOCK.defaultBlockState(),
                    Blocks.BLACKSTONE.defaultBlockState(),
                    Blocks.ORANGE_STAINED_GLASS.defaultBlockState());
            case "frost" -> new Palette(
                    Blocks.PACKED_ICE.defaultBlockState(),
                    Blocks.POLISHED_DIORITE.defaultBlockState(),
                    Blocks.QUARTZ_BRICKS.defaultBlockState(),
                    Blocks.BLUE_ICE.defaultBlockState(),
                    Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
            case "jade" -> new Palette(
                    Blocks.STONE_BRICKS.defaultBlockState(),
                    Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                    Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    Blocks.LIME_STAINED_GLASS.defaultBlockState());
            case "toxic" -> new Palette(
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.OXIDIZED_CUT_COPPER.defaultBlockState(),
                    Blocks.WAXED_CUT_COPPER.defaultBlockState(),
                    Blocks.DEEPSLATE.defaultBlockState(),
                    Blocks.GREEN_STAINED_GLASS.defaultBlockState());
            default -> new Palette(
                    Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    Blocks.PURPUR_BLOCK.defaultBlockState(),
                    Blocks.OBSIDIAN.defaultBlockState(),
                    Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
        };
    }
}
