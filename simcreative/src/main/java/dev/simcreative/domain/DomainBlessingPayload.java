package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Network payloads for Endless Abyss 3-pick-1 blessing selection & optional cash-out. */
public final class DomainBlessingPayload {
    private DomainBlessingPayload() { }

    public record Offer(int clearedFloor, List<String> blessingIds, boolean canCashOut) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_blessing_offer"));
        public static final StreamCodec<FriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.of(
                DomainBlessingPayload::encodeOffer, DomainBlessingPayload::decodeOffer);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final int MAX_OFFER_IDS = 8;

    public record Pick(int clearedFloor, String blessingId, boolean cashOut) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_blessing_pick"));
        public static final StreamCodec<FriendlyByteBuf, Pick> STREAM_CODEC = StreamCodec.of(
                DomainBlessingPayload::encodePick, DomainBlessingPayload::decodePick);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void encodeOffer(FriendlyByteBuf b, Offer p) {
        b.writeVarInt(p.clearedFloor());
        List<String> list = p.blessingIds() == null ? List.of() : p.blessingIds();
        int n = Math.min(MAX_OFFER_IDS, list.size());
        b.writeVarInt(n);
        for (int i = 0; i < n; i++) writeStr(b, list.get(i));
        b.writeBoolean(p.canCashOut());
    }

    private static Offer decodeOffer(FriendlyByteBuf b) {
        int floor = b.readVarInt();
        int n = b.readVarInt();
        if (n < 0 || n > MAX_OFFER_IDS) {
            throw new io.netty.handler.codec.DecoderException("Blessing offer count out of bounds: " + n);
        }
        List<String> ids = new ArrayList<>(n);
        for (int i = 0; i < n; i++) ids.add(readStr(b));
        boolean canCashOut = b.readBoolean();
        return new Offer(floor, List.copyOf(ids), canCashOut);
    }

    private static void encodePick(FriendlyByteBuf b, Pick p) {
        b.writeVarInt(p.clearedFloor());
        writeStr(b, p.blessingId());
        b.writeBoolean(p.cashOut());
    }

    private static Pick decodePick(FriendlyByteBuf b) {
        return new Pick(b.readVarInt(), readStr(b), b.readBoolean());
    }

    private static void writeStr(FriendlyByteBuf b, String s) {
        byte[] bytes = (s == null ? "" : s).getBytes(StandardCharsets.UTF_8);
        b.writeVarInt(bytes.length);
        b.writeBytes(bytes);
    }

    private static String readStr(FriendlyByteBuf b) {
        int len = b.readVarInt();
        if (len < 0 || len > 1024) throw new io.netty.handler.codec.DecoderException("String too large");
        byte[] bytes = new byte[len];
        b.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
