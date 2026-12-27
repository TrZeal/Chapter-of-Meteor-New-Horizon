package com.cmnh.curvymagic.block;

import com.cmnh.curvymagic.CurvyMagicMod;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lightweight BlockEntity on each {@link WanjiPortalAnchorBlock} storing the
 * canonical {@code BOTTOM_LEFT} origin position and portal activation tick so
 * teardown and client pull-open animation stay 100% deterministic.
 */
public final class WanjiPortalAnchorBlockEntity extends BlockEntity {
    private static final String KEY_HAS_ORIGIN = "has_origin";
    private static final String KEY_OX = "ox";
    private static final String KEY_OY = "oy";
    private static final String KEY_OZ = "oz";
    private static final String KEY_OPEN_TICK = "open_tick";

    @Nullable
    private BlockPos originPos;
    private long openGameTime;

    public WanjiPortalAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BE.get(), pos, state);
    }

    @Nullable
    public BlockPos getOriginPos() {
        return this.originPos;
    }

    public long getOpenGameTime() {
        return this.openGameTime;
    }

    public void setPortalBinding(@Nullable BlockPos originPos, long openGameTime) {
        this.originPos = originPos == null ? null : originPos.immutable();
        this.openGameTime = openGameTime;
        setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState st = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, st, st, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.originPos != null) {
            tag.putBoolean(KEY_HAS_ORIGIN, true);
            tag.putInt(KEY_OX, this.originPos.getX());
            tag.putInt(KEY_OY, this.originPos.getY());
            tag.putInt(KEY_OZ, this.originPos.getZ());
        }
        tag.putLong(KEY_OPEN_TICK, this.openGameTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.getBoolean(KEY_HAS_ORIGIN)) {
            this.originPos = new BlockPos(tag.getInt(KEY_OX), tag.getInt(KEY_OY), tag.getInt(KEY_OZ));
        } else {
            this.originPos = null;
        }
        this.openGameTime = tag.getLong(KEY_OPEN_TICK);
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
