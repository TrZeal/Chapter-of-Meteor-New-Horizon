package dev.simcreative;

import dev.simcreative.domain.AutoDomainGateBlockEntity;
import dev.simcreative.domain.AutoDomainPayload;
import dev.simcreative.domain.DomainBlessingPayload;
import dev.simcreative.domain.DomainClientBridge;
import dev.simcreative.domain.DomainLobbyPayload;
import dev.simcreative.domain.DomainManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;

public final class ModNetwork {
    private ModNetwork() { }

    public interface BufCodec<T> {
        StreamCodec<FriendlyByteBuf, T> codec();
    }

    public record TakeItemPayload(String itemId, int mode) implements CustomPacketPayload {
        public static final Type<TakeItemPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "take_item"));
        public static final StreamCodec<FriendlyByteBuf, TakeItemPayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> { writeString(buf, p.itemId()); buf.writeVarInt(p.mode()); },
                buf -> new TakeItemPayload(readString(buf), buf.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record CatalogPayload(List<CategoryView> categories, List<String> unlocked,
                                 List<Integer> itemIndices, List<String> itemIds, List<String> itemCategories,
                                 List<String> unlockedAbilities, List<String> lockedItems) implements CustomPacketPayload {
        public record CategoryView(String id, String parent, String display, String icon) { }
        public static final Type<CatalogPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "catalog"));
        public static final StreamCodec<FriendlyByteBuf, CatalogPayload> STREAM_CODEC = StreamCodec.of(ModNetwork::encode, ModNetwork::decodeCatalog);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(TakeItemPayload.TYPE, TakeItemPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) AuthorityService.takeCreativeItem(sp, payload.itemId(), payload.mode(), false); }));
        registrar.playToClient(CatalogPayload.TYPE, CatalogPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientCatalog.set(payload)));
        registrar.playToClient(DomainLobbyPayload.OpenLobby.TYPE, DomainLobbyPayload.OpenLobby.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> DomainClientBridge.openLobby(payload)));
        registrar.playToServer(DomainLobbyPayload.LaunchRequest.TYPE, DomainLobbyPayload.LaunchRequest.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        DomainManager.onLobbyLaunch(sp, payload);
                    }
                }));
        registrar.playToClient(DomainBlessingPayload.Offer.TYPE, DomainBlessingPayload.Offer.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> DomainClientBridge.openBlessing(payload)));
        registrar.playToServer(DomainBlessingPayload.Pick.TYPE, DomainBlessingPayload.Pick.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        DomainManager.onBlessingPick(sp, payload);
                    }
                }));
        registrar.playToClient(AutoDomainPayload.OpenScreen.TYPE, AutoDomainPayload.OpenScreen.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> DomainClientBridge.openAutoGate(payload)));
        registrar.playToServer(AutoDomainPayload.Configure.TYPE, AutoDomainPayload.Configure.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp
                            && sp.distanceToSqr(payload.gatePos().getX() + 0.5, payload.gatePos().getY() + 0.5, payload.gatePos().getZ() + 0.5) <= 144.0
                            && sp.serverLevel().getBlockEntity(payload.gatePos()) instanceof AutoDomainGateBlockEntity be) {
                        be.applyConfigure(sp, payload.domainId(), payload.tier(), payload.enabled());
                    }
                }));
    }

    private static void encode(FriendlyByteBuf b, CatalogPayload p) {
        b.writeVarInt(p.categories().size());
        for (CatalogPayload.CategoryView c : p.categories()) {
            writeString(b, c.id()); writeString(b, c.parent() == null ? "" : c.parent());
            writeString(b, c.display()); writeString(b, c.icon());
        }
        b.writeVarInt(p.unlocked().size());
        for (String s : p.unlocked()) writeString(b, s);
        b.writeVarInt(p.itemIds().size());
        for (int i = 0; i < p.itemIds().size(); i++) {
            b.writeVarInt(p.itemIndices().get(i));
            writeString(b, p.itemIds().get(i)); writeString(b, p.itemCategories().get(i));
        }
        b.writeVarInt(p.unlockedAbilities().size());
        for (String s : p.unlockedAbilities()) writeString(b, s);
        b.writeVarInt(p.lockedItems().size());
        for (String s : p.lockedItems()) writeString(b, s);
    }

    private static CatalogPayload decodeCatalog(FriendlyByteBuf b) {
        int n = b.readVarInt();
        List<CatalogPayload.CategoryView> cats = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String id = readString(b), parent = readString(b), display = readString(b), icon = readString(b);
            cats.add(new CatalogPayload.CategoryView(id, parent.isEmpty() ? null : parent, display, icon));
        }
        List<String> unlocked = new ArrayList<>();
        for (int i = 0, c = b.readVarInt(); i < c; i++) unlocked.add(readString(b));
        int items = b.readVarInt();
        List<Integer> indices = new ArrayList<>(items);
        List<String> ids = new ArrayList<>(items);
        List<String> itemCats = new ArrayList<>(items);
        for (int i = 0; i < items; i++) {
            indices.add(b.readVarInt()); ids.add(readString(b)); itemCats.add(readString(b));
        }
        List<String> abilities = new ArrayList<>();
        for (int i = 0, c = b.readVarInt(); i < c; i++) abilities.add(readString(b));
        List<String> locked = new ArrayList<>();
        for (int i = 0, c = b.readVarInt(); i < c; i++) locked.add(readString(b));
        return new CatalogPayload(List.copyOf(cats), List.copyOf(unlocked), List.copyOf(indices), List.copyOf(ids),
                List.copyOf(itemCats), List.copyOf(abilities), List.copyOf(locked));
    }

    private static void writeString(FriendlyByteBuf b, String s) {
        byte[] bytes = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        b.writeVarInt(bytes.length);
        b.writeBytes(bytes);
    }
    private static String readString(FriendlyByteBuf b) {
        int length = b.readVarInt();
        if (length < 0 || length > 1_048_576) throw new io.netty.handler.codec.DecoderException("String too big");
        byte[] bytes = new byte[length];
        b.readBytes(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }
}
