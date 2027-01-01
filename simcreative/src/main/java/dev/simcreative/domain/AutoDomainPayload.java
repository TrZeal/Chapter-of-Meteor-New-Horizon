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

/** Network payloads for opening and configuring the Automated Astral Domain Gate. */
public final class AutoDomainPayload {
    private AutoDomainPayload() { }

    public record OpenScreen(
            BlockPos gatePos,
            List<DomainLobbyPayload.DomainView> domains,
            String selectedDomainId,
            int selectedTier,
            boolean enabled,
            int status,
            int nearbyBots,
            int nearbyKeys,
            int energyStored,
            int progressPct,
            int totalRuns
    ) implements CustomPacketPayload {
        public static final Type<OpenScreen> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "auto_domain_open"));
        public static final StreamCodec<FriendlyByteBuf, OpenScreen> STREAM_CODEC = StreamCodec.of(
                AutoDomainPayload::encodeOpen, AutoDomainPayload::decodeOpen);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Configure(BlockPos gatePos, String domainId, int tier, boolean enabled)
            implements CustomPacketPayload {
        public static final Type<Configure> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "auto_domain_configure"));
        public static final StreamCodec<FriendlyByteBuf, Configure> STREAM_CODEC = StreamCodec.of(
                AutoDomainPayload::encodeConfigure, AutoDomainPayload::decodeConfigure);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void encodeOpen(FriendlyByteBuf b, OpenScreen p) {
        b.writeBlockPos(p.gatePos());
        List<DomainLobbyPayload.DomainView> domains = p.domains() == null ? List.of() : p.domains();
        int dc = Math.min(DomainLobbyPayload.MAX_DOMAINS, domains.size());
        b.writeVarInt(dc);
        for (int i = 0; i < dc; i++) {
            DomainLobbyPayload.writeDomainView(b, domains.get(i));
        }
        writeStr(b, p.selectedDomainId());
        b.writeVarInt(p.selectedTier());
        b.writeBoolean(p.enabled());
        b.writeVarInt(p.status());
        b.writeVarInt(p.nearbyBots());
        b.writeVarInt(p.nearbyKeys());
        b.writeVarInt(p.energyStored());
        b.writeVarInt(p.progressPct());
        b.writeVarInt(p.totalRuns());
    }

    private static OpenScreen decodeOpen(FriendlyByteBuf b) {
        BlockPos gatePos = b.readBlockPos();
        int dc = DomainLobbyPayload.readBoundedCount(b, DomainLobbyPayload.MAX_DOMAINS, "auto_domains");
        List<DomainLobbyPayload.DomainView> domains = new ArrayList<>(dc);
        for (int i = 0; i < dc; i++) {
            domains.add(DomainLobbyPayload.readDomainView(b));
        }
        return new OpenScreen(
                gatePos,
                List.copyOf(domains),
                readStr(b),
                b.readVarInt(),
                b.readBoolean(),
                b.readVarInt(),
                b.readVarInt(),
                b.readVarInt(),
                b.readVarInt(),
                b.readVarInt(),
                b.readVarInt());
    }

    private static void encodeConfigure(FriendlyByteBuf b, Configure p) {
        b.writeBlockPos(p.gatePos());
        writeStr(b, p.domainId());
        b.writeVarInt(p.tier());
        b.writeBoolean(p.enabled());
    }

    private static Configure decodeConfigure(FriendlyByteBuf b) {
        return new Configure(b.readBlockPos(), readStr(b), b.readVarInt(), b.readBoolean());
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
