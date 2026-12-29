package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Network payloads for opening the Domain Gate Lobby Screen (S2C) and launching a domain run (C2S). */
public final class DomainLobbyPayload {
    private DomainLobbyPayload() { }

    public record SpawnView(String entityId, int count, boolean boss) { }

    public record WaveView(List<SpawnView> spawns) { }

    public record TierView(
            int tier,
            String name,
            int timeLimitSeconds,
            String ticketItem,
            int ticketCount,
            int waveCount,
            int hostilityLevel,
            int mobHostilityLevel,
            int bossHostilityLevel,
            double spawnCountScale,
            List<WaveView> waves
    ) { }

    public record DomainView(
            String id,
            String name,
            int categoryOrdinal,
            String iconItem,
            int arenaTypeOrdinal,
            List<String> artifactSets,
            String leylineTitle,
            String leylineDesc,
            double leyMobHpMult,
            double leyMobDmgMult,
            double hostilityHpFactor,
            double hostilityDmgFactor,
            int hostilityMaxTraits,
            int partyExtraHostility,
            int endlessPerFloorHostility,
            List<TierView> tiers
    ) { }

    public record CandidateView(UUID id, String name, boolean ftbTeammate, int distance) { }

    public record LeaderboardView(String playerName, int bestFloor) { }

    public record OpenLobby(BlockPos gatePos, List<DomainView> domains, List<CandidateView> candidates,
                            int personalBestFloor, List<LeaderboardView> leaderboard)
            implements CustomPacketPayload {
        public static final Type<OpenLobby> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_open_lobby"));
        public static final StreamCodec<FriendlyByteBuf, OpenLobby> STREAM_CODEC = StreamCodec.of(
                DomainLobbyPayload::encodeOpen, DomainLobbyPayload::decodeOpen);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record LaunchRequest(BlockPos gatePos, String domainId, int tier, List<UUID> teammates)
            implements CustomPacketPayload {
        public static final Type<LaunchRequest> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_launch"));
        public static final StreamCodec<FriendlyByteBuf, LaunchRequest> STREAM_CODEC = StreamCodec.of(
                DomainLobbyPayload::encodeLaunch, DomainLobbyPayload::decodeLaunch);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Shared server-side builder so both Domain Gate and Automated Domain Gate show identical live wave & stat data. */
    public static DomainView buildDomainView(DomainConfig.DomainDefinition def, String fallbackIcon) {
        DomainConfig.Settings s = DomainConfig.settings();
        DomainConfig.LeylineDisorder ley = def.leyline_disorder;
        String leyTitle = (ley == null || ley.title == null) ? "" : ley.title;
        String leyDesc = (ley == null || ley.description == null) ? "" : ley.description;
        double leyHp = (ley != null && ley.mob_health_multiplier > 0.0) ? ley.mob_health_multiplier : 1.0;
        double leyDmg = (ley != null && ley.mob_damage_multiplier > 0.0) ? ley.mob_damage_multiplier : 1.0;
        int leyL2Bonus = (int) Math.round((Math.max(leyHp, leyDmg) - 1.0) * 25.0);

        boolean isBossDomain = def.category == DomainConfig.DomainCategory.BOSS;
        boolean isEndless = def.category == DomainConfig.DomainCategory.ENDLESS;

        List<TierView> tiers = new ArrayList<>();
        if (def.difficulties != null) {
            for (DomainConfig.DifficultyDef d : def.difficulties) {
                if (d == null) continue;
                int tier = Math.max(1, Math.min(5, d.tier));
                double countScale = isEndless ? 1.0 : DomainConfig.tierSpawnCountMultiplier(tier);

                List<WaveView> waveViews = new ArrayList<>();
                boolean hasBossInWaves = isBossDomain;
                if (!isEndless) {
                    List<DomainConfig.WaveDef> resolved = DomainWaveEngine.resolveWaves(def, tier);
                    for (DomainConfig.WaveDef w : resolved) {
                        if (w == null || w.spawns == null || w.spawns.isEmpty()) continue;
                        List<SpawnView> sv = new ArrayList<>();
                        for (DomainConfig.SpawnEntry se : w.spawns) {
                            if (se == null || se.entity == null || se.entity.isBlank() || se.count <= 0) continue;
                            if (se.boss) hasBossInWaves = true;
                            int actualCount = se.boss
                                    ? Math.max(1, se.count)
                                    : Math.max(1, Math.min(s.max_spawns_per_entry, (int) Math.round(se.count * countScale)));
                            sv.add(new SpawnView(se.entity.trim(), actualCount, se.boss));
                        }
                        if (!sv.isEmpty()) {
                            waveViews.add(new WaveView(List.copyOf(sv)));
                        }
                    }
                }

                int mobLv = DomainConfig.tierHostilityLevel(tier) + leyL2Bonus;
                int bossLv = (hasBossInWaves || isEndless) ? (mobLv + s.boss_extra_hostility_level) : 0;
                int displayLv = isBossDomain ? bossLv : mobLv;
                int wc = isEndless ? 0 : Math.max(1, waveViews.size());
                tiers.add(new TierView(
                        tier,
                        d.name == null ? DomainInstance.romanTier(tier) : d.name,
                        d.time_limit_seconds,
                        d.ticket_item == null ? ("simcreative:domain_key_" + tier) : d.ticket_item,
                        Math.max(1, d.ticket_count),
                        wc,
                        displayLv,
                        mobLv,
                        bossLv,
                        countScale,
                        List.copyOf(waveViews)));
            }
        }

        return new DomainView(
                def.id,
                def.name,
                def.category == null ? 0 : def.category.ordinal(),
                def.icon == null ? fallbackIcon : def.icon,
                def.arena_type == null ? 0 : def.arena_type.ordinal(),
                def.artifact_sets == null ? List.of() : List.copyOf(def.artifact_sets),
                leyTitle,
                leyDesc,
                leyHp,
                leyDmg,
                DomainConfig.hostilityHealthFactor(),
                DomainConfig.hostilityDamageFactor(),
                DomainConfig.hostilityMaxTraits(),
                s.party_extra_hostility_per_member,
                s.endless_hostility_per_floor,
                List.copyOf(tiers));
    }

    public static void writeDomainView(FriendlyByteBuf b, DomainView d) {
        writeStr(b, d.id());
        writeStr(b, d.name());
        b.writeVarInt(d.categoryOrdinal());
        writeStr(b, d.iconItem());
        b.writeVarInt(d.arenaTypeOrdinal());
        b.writeVarInt(d.artifactSets().size());
        for (String s : d.artifactSets()) writeStr(b, s);
        writeStr(b, d.leylineTitle());
        writeStr(b, d.leylineDesc());
        b.writeDouble(d.leyMobHpMult());
        b.writeDouble(d.leyMobDmgMult());
        b.writeDouble(d.hostilityHpFactor());
        b.writeDouble(d.hostilityDmgFactor());
        b.writeVarInt(d.hostilityMaxTraits());
        b.writeVarInt(d.partyExtraHostility());
        b.writeVarInt(d.endlessPerFloorHostility());
        b.writeVarInt(d.tiers().size());
        for (TierView t : d.tiers()) {
            b.writeVarInt(t.tier());
            writeStr(b, t.name());
            b.writeVarInt(t.timeLimitSeconds());
            writeStr(b, t.ticketItem());
            b.writeVarInt(t.ticketCount());
            b.writeVarInt(t.waveCount());
            b.writeVarInt(t.hostilityLevel());
            b.writeVarInt(t.mobHostilityLevel());
            b.writeVarInt(t.bossHostilityLevel());
            b.writeDouble(t.spawnCountScale());
            b.writeVarInt(t.waves().size());
            for (WaveView w : t.waves()) {
                b.writeVarInt(w.spawns().size());
                for (SpawnView sv : w.spawns()) {
                    writeStr(b, sv.entityId());
                    b.writeVarInt(sv.count());
                    b.writeBoolean(sv.boss());
                }
            }
        }
    }

    public static DomainView readDomainView(FriendlyByteBuf b) {
        String id = readStr(b);
        String name = readStr(b);
        int cat = b.readVarInt();
        String icon = readStr(b);
        int arena = b.readVarInt();
        int sc = Math.min(32, Math.max(0, b.readVarInt()));
        List<String> sets = new ArrayList<>(sc);
        for (int j = 0; j < sc; j++) sets.add(readStr(b));
        String leyTitle = readStr(b);
        String leyDesc = readStr(b);
        double leyHp = b.readDouble();
        double leyDmg = b.readDouble();
        double hpFactor = b.readDouble();
        double dmgFactor = b.readDouble();
        int maxTraits = b.readVarInt();
        int partyExtra = b.readVarInt();
        int endlessExtra = b.readVarInt();
        int tc = Math.min(16, Math.max(0, b.readVarInt()));
        List<TierView> tiers = new ArrayList<>(tc);
        for (int j = 0; j < tc; j++) {
            int tier = b.readVarInt();
            String tName = readStr(b);
            int timeLimit = b.readVarInt();
            String ticketItem = readStr(b);
            int ticketCount = b.readVarInt();
            int waveCount = b.readVarInt();
            int hostLv = b.readVarInt();
            int mobLv = b.readVarInt();
            int bossLv = b.readVarInt();
            double countScale = b.readDouble();
            int wc = Math.min(16, Math.max(0, b.readVarInt()));
            List<WaveView> waves = new ArrayList<>(wc);
            for (int wi = 0; wi < wc; wi++) {
                int spc = Math.min(32, Math.max(0, b.readVarInt()));
                List<SpawnView> spawns = new ArrayList<>(spc);
                for (int si = 0; si < spc; si++) {
                    spawns.add(new SpawnView(readStr(b), b.readVarInt(), b.readBoolean()));
                }
                waves.add(new WaveView(List.copyOf(spawns)));
            }
            tiers.add(new TierView(
                    tier, tName, timeLimit, ticketItem, ticketCount, waveCount,
                    hostLv, mobLv, bossLv, countScale, List.copyOf(waves)));
        }
        return new DomainView(
                id, name, cat, icon, arena, List.copyOf(sets), leyTitle, leyDesc,
                leyHp, leyDmg, hpFactor, dmgFactor, maxTraits, partyExtra, endlessExtra,
                List.copyOf(tiers));
    }

    private static void encodeOpen(FriendlyByteBuf b, OpenLobby p) {
        b.writeBlockPos(p.gatePos());
        b.writeVarInt(p.domains().size());
        for (DomainView d : p.domains()) {
            writeDomainView(b, d);
        }
        b.writeVarInt(p.candidates().size());
        for (CandidateView c : p.candidates()) {
            b.writeUUID(c.id());
            writeStr(b, c.name());
            b.writeBoolean(c.ftbTeammate());
            b.writeVarInt(c.distance());
        }
        b.writeVarInt(p.personalBestFloor());
        b.writeVarInt(p.leaderboard().size());
        for (LeaderboardView lb : p.leaderboard()) {
            writeStr(b, lb.playerName());
            b.writeVarInt(lb.bestFloor());
        }
    }

    private static OpenLobby decodeOpen(FriendlyByteBuf b) {
        BlockPos gatePos = b.readBlockPos();
        int dc = Math.min(128, Math.max(0, b.readVarInt()));
        List<DomainView> domains = new ArrayList<>(dc);
        for (int i = 0; i < dc; i++) {
            domains.add(readDomainView(b));
        }
        int cc = Math.min(32, Math.max(0, b.readVarInt()));
        List<CandidateView> cands = new ArrayList<>(cc);
        for (int i = 0; i < cc; i++) {
            cands.add(new CandidateView(b.readUUID(), readStr(b), b.readBoolean(), b.readVarInt()));
        }
        int personalBest = b.readVarInt();
        int lbc = Math.min(20, Math.max(0, b.readVarInt()));
        List<LeaderboardView> lb = new ArrayList<>(lbc);
        for (int i = 0; i < lbc; i++) {
            lb.add(new LeaderboardView(readStr(b), b.readVarInt()));
        }
        return new OpenLobby(gatePos, List.copyOf(domains), List.copyOf(cands), personalBest, List.copyOf(lb));
    }

    private static void encodeLaunch(FriendlyByteBuf b, LaunchRequest p) {
        b.writeBlockPos(p.gatePos());
        writeStr(b, p.domainId());
        b.writeVarInt(p.tier());
        b.writeVarInt(p.teammates().size());
        for (UUID id : p.teammates()) b.writeUUID(id);
    }

    private static LaunchRequest decodeLaunch(FriendlyByteBuf b) {
        BlockPos pos = b.readBlockPos();
        String domainId = readStr(b);
        int tier = b.readVarInt();
        int count = Math.min(16, Math.max(0, b.readVarInt()));
        List<UUID> mates = new ArrayList<>(count);
        for (int i = 0; i < count; i++) mates.add(b.readUUID());
        return new LaunchRequest(pos, domainId, tier, List.copyOf(mates));
    }

    private static void writeStr(FriendlyByteBuf b, String s) {
        byte[] bytes = (s == null ? "" : s).getBytes(StandardCharsets.UTF_8);
        b.writeVarInt(bytes.length);
        b.writeBytes(bytes);
    }

    private static String readStr(FriendlyByteBuf b) {
        int len = b.readVarInt();
        if (len < 0 || len > 65536) throw new io.netty.handler.codec.DecoderException("String too large");
        byte[] bytes = new byte[len];
        b.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
