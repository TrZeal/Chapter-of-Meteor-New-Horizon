package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity anchoring the floating 3D Astral Ignition Sword (simcreative:domain_pylon)
 * rendered by DomainPylonRenderer and ensuring its upper full-body interaction proxies exist.
 */
public final class DomainPylonBlockEntity extends BlockEntity {
    private boolean proxiesVerified = false;

    public DomainPylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DOMAIN_PYLON_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DomainPylonBlockEntity be) {
        if (level.isClientSide() || be.proxiesVerified) return;
        be.proxiesVerified = true;
        DomainProxyBlock.placeSwordProxies(level, pos);
    }
}
