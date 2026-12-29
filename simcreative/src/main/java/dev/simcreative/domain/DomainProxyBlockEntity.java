package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lightweight BlockEntity storing the relative offset to the owning master block
 * (DomainGateBlock, AutoDomainGateBlock, or DomainPylonBlock) and part archetype.
 */
public final class DomainProxyBlockEntity extends BlockEntity {
    public static final int KIND_GATE = 1;
    public static final int KIND_SWORD = 2;

    private int offX = 0;
    private int offY = 0;
    private int offZ = 0;
    private int kind = KIND_GATE;

    public DomainProxyBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DOMAIN_PROXY_BE.get(), pos, state);
    }

    public void bind(BlockPos masterPos, int kind) {
        this.offX = masterPos.getX() - worldPosition.getX();
        this.offY = masterPos.getY() - worldPosition.getY();
        this.offZ = masterPos.getZ() - worldPosition.getZ();
        this.kind = kind;
        setChanged();
    }

    public BlockPos masterPos() {
        return worldPosition.offset(offX, offY, offZ);
    }

    public int kind() {
        return kind;
    }

    public boolean isBoundTo(BlockPos master) {
        return master != null && masterPos().equals(master);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("ox", offX);
        tag.putInt("oy", offY);
        tag.putInt("oz", offZ);
        tag.putInt("k", kind);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        offX = tag.getInt("ox");
        offY = tag.getInt("oy");
        offZ = tag.getInt("oz");
        kind = tag.contains("k") ? tag.getInt("k") : KIND_GATE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
