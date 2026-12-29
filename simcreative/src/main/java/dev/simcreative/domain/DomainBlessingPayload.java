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

    public record Offer(int clearedFloor, List<String> blessingIds) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_blessing_offer"));
        public static final StreamCodec<FriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.of(
                DomainBlessingPayload::encodeOffer, DomainBlessingPayload::decodeOffer);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Pick(String blessingId, boolean cashOut) implements CustomPacketPayload {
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
        b.writeVarInt(p.blessingIds().size());
        for (String id : p.blessingIds()) writeStr(b, id);
    }

    private static Offer decodeOffer(FriendlyByteBuf b) {
        int floor = b.readVarInt();
        int n = Math.min(8, Math.max(0, b.readVarInt()));
        List<String> ids = new ArrayList<>(n);
        for (int i = 0; i < n; i++) ids.add(readStr(b));
        return new Offer(floor, List.copyOf(ids));
    }

    private static void encodePick(FriendlyByteBuf b, Pick p) {
        writeStr(b, p.blessingId());
        b.writeBoolean(p.cashOut());
    }

    private static Pick decodePick(FriendlyByteBuf b) {
        return new Pick(readStr(b), b.readBoolean());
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
