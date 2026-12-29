package com.cmnh.curvymagic.block;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity powering real entity rendering inside {@code curvy_magic:jarred_bookwyrm}
 * (1-block containment jar) and {@code curvy_magic:jarred_spirit} (2-block tall grand vessel),
 * preserving the exact captured Occultism spirit type across placement and pickup.
 */
public final class JarredMobBlockEntity extends BlockEntity {
    public static final String KEY_ENTITY = "spirit_entity";
    public static final String DEFAULT_BOOKWYRM = "ars_nouveau:bookwyrm";
    public static final String DEFAULT_SPIRIT = "occultism:djinni";

    private static final Set<String> KNOWN_SPIRITS = Set.of(
        "occultism:foliot",
        "occultism:djinni",
        "occultism:afrit",
        "occultism:marid"
    );

    private String entityId;

    public JarredMobBlockEntity(BlockPos pos, BlockState state) {
        super(CurvyMagicMod.JARRED_MOB_BE.get(), pos, state);
        this.entityId = isSpiritJar(state) ? DEFAULT_SPIRIT : DEFAULT_BOOKWYRM;
    }

    public boolean isSpiritJar() {
        return isSpiritJar(getBlockState());
    }

    public static boolean isSpiritJar(@Nullable BlockState state) {
        return state != null && state.is(CurvyMagicMod.JARRED_SPIRIT_BLOCK.get());
    }

    public String getEntityId() {
        if (this.entityId == null || this.entityId.isBlank()) {
            return isSpiritJar() ? DEFAULT_SPIRIT : DEFAULT_BOOKWYRM;
        }
        return this.entityId;
    }

    public void setEntityId(@Nullable String id) {
        this.entityId = isSpiritJar() ? normalizeSpiritId(id) : DEFAULT_BOOKWYRM;
        setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState st = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, st, st, 3);
        }
    }

    public static String normalizeSpiritId(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return DEFAULT_SPIRIT;
        String trimmed = raw.trim();
        return KNOWN_SPIRITS.contains(trimmed) ? trimmed : DEFAULT_SPIRIT;
    }

    public static String readSpiritId(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return DEFAULT_SPIRIT;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd != null && !cd.isEmpty()) {
            CompoundTag tag = cd.copyTag();
            if (tag.contains(KEY_ENTITY)) {
                return normalizeSpiritId(tag.getString(KEY_ENTITY));
            }
        }
        return DEFAULT_SPIRIT;
    }

    public static ItemStack makeJarredSpiritStack(@Nullable String entityId) {
        ItemStack stack = new ItemStack(CurvyMagicMod.JARRED_SPIRIT_ITEM.get());
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_ENTITY, normalizeSpiritId(entityId));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(KEY_ENTITY, getEntityId());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(KEY_ENTITY)) {
            String raw = tag.getString(KEY_ENTITY);
            this.entityId = isSpiritJar() ? normalizeSpiritId(raw) : DEFAULT_BOOKWYRM;
        } else {
            this.entityId = isSpiritJar() ? DEFAULT_SPIRIT : DEFAULT_BOOKWYRM;
        }
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        if (isSpiritJar()) {
            CustomData cd = input.get(DataComponents.CUSTOM_DATA);
            if (cd != null && !cd.isEmpty()) {
                CompoundTag tag = cd.copyTag();
                if (tag.contains(KEY_ENTITY)) {
                    this.entityId = normalizeSpiritId(tag.getString(KEY_ENTITY));
                }
            }
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (isSpiritJar()) {
            CompoundTag tag = new CompoundTag();
            tag.putString(KEY_ENTITY, getEntityId());
            components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
