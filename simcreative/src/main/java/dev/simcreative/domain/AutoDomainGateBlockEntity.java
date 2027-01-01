package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * BlockEntity driving the Automated Astral Domain Gate (simcreative:auto_domain_gate):
 * - Scans all containers within a 3-block radius (7x5x7) every second (deduplicating double chests).
 * - Detects simcreative:domain_bot items in nearby containers (never consumed; 1..8 bots scale speed & 2★/3★ quality).
 * - Automatically pulls 1 matching tier key per completed run from the internal key buffer or nearby containers.
 * - Deposits complete L2Artifacts set(s), abundant artifact experience, crystals, and boss drops directly
 *   into nearby containers, pausing cleanly without wasting keys if all nearby containers are full.
 * - Optionally accepts FE power (2,000 FE/t) for 2x overdrive speed; works natively at full standard speed without FE.
 */
public final class AutoDomainGateBlockEntity extends BlockEntity {
    public static final int SCAN_RADIUS_XZ = 3;
    public static final int SCAN_MIN_Y = -1;
    public static final int SCAN_MAX_Y = 3;
    public static final int MAX_EFFECTIVE_BOTS = 8;

    public static final int MAX_PROGRESS = 40_000; // 400 ticks (20s) at 100 units/tick (1 bot, no FE overdrive)
    public static final int ENERGY_CAPACITY = 1_000_000;
    public static final int MAX_RECEIVE = 32_000;
    public static final int OVERDRIVE_FE_PER_TICK = 2_000;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_NO_BOT = 1;
    public static final int STATUS_NO_KEY = 2;
    public static final int STATUS_OUTPUT_FULL = 3;
    public static final int STATUS_RUNNING = 4;

    private String domainId = "";
    private String domainName = "";
    private int tier = 1;
    private boolean enabled = false;
    private boolean bossDomain = false;
    private String bossEntityId = "";
    private String previewItemId = "";

    private int progress = 0;
    private int status = STATUS_IDLE;
    private int totalRuns = 0;
    private int syncedBots = 0;
    private int syncedKeys = 0;
    private boolean syncedOverdrive = false;
    private int animTicks = 0;

    private int scanCooldown = 0;
    private boolean proxiesVerified = false;
    private final List<BlockPos> cachedContainers = new ArrayList<>();
    private final List<BlockPos> cachedBotContainers = new ArrayList<>();
    private List<ItemStack> pendingOutputs = null;
    private boolean pendingKeysPaid = false;
    /** Separate persistent queue exclusively for rolled-back key refunds (never mixed with reward outputs). */
    private List<ItemStack> pendingKeyRefunds = null;

    private final ItemStackHandler keyBuffer = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isMatchingKey(stack);
        }
    };

    private final IItemHandler automationItemHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return keyBuffer.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isMatchingKey(stack)) return stack;
            return keyBuffer.insertItem(0, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return keyBuffer.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isMatchingKey(stack);
        }
    };

    private final GateEnergyStorage energy = new GateEnergyStorage(ENERGY_CAPACITY, MAX_RECEIVE);

    public AutoDomainGateBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.AUTO_DOMAIN_GATE_BE.get(), pos, state);
    }

    public String domainId() { return domainId; }
    public String domainName() { return domainName; }
    public int tier() { return tier; }
    public boolean isEnabled() { return enabled; }
    public boolean isBossDomain() { return bossDomain; }
    public String bossEntityId() { return bossEntityId; }
    public String previewItemId() { return previewItemId; }
    public int progress() { return progress; }
    public int progressPct() { return Math.max(0, Math.min(100, Math.round(100.0F * progress / MAX_PROGRESS))); }
    public int status() { return status; }
    public int totalRuns() { return totalRuns; }
    public int syncedBots() { return syncedBots; }
    public int syncedKeys() { return syncedKeys; }
    public boolean syncedOverdrive() { return syncedOverdrive; }
    public int animTicks() { return animTicks; }
    public int energyStored() { return energy.getEnergyStored(); }
    public ItemStackHandler keyBuffer() { return keyBuffer; }
    public IItemHandler automationItemHandler() { return automationItemHandler; }
    public IEnergyStorage energyStorage() { return energy; }

    /** Drains already-paid pending outputs when the block is broken so paid rewards are never lost. */
    public List<ItemStack> drainPaidPendingOutputs() {
        if (!pendingKeysPaid || pendingOutputs == null || pendingOutputs.isEmpty()) {
            return List.of();
        }
        List<ItemStack> copy = new ArrayList<>(pendingOutputs.size());
        for (ItemStack st : pendingOutputs) {
            if (st != null && !st.isEmpty()) copy.add(st.copy());
        }
        pendingOutputs = null;
        pendingKeysPaid = false;
        setChanged();
        return copy;
    }

    /** Drains any unreturned key refunds when the block is broken so keys are never lost. */
    public List<ItemStack> drainPendingKeyRefunds() {
        if (pendingKeyRefunds == null || pendingKeyRefunds.isEmpty()) {
            return List.of();
        }
        List<ItemStack> copy = new ArrayList<>(pendingKeyRefunds.size());
        for (ItemStack st : pendingKeyRefunds) {
            if (st != null && !st.isEmpty()) copy.add(st.copy());
        }
        pendingKeyRefunds = null;
        setChanged();
        return copy;
    }

    public static int computeStarRating(int botCount) {
        return botCount >= 2 ? 3 : 2;
    }

    public static int computeProgressPerTick(int botCount, boolean overdrive) {
        int eff = Math.max(0, Math.min(MAX_EFFECTIVE_BOTS, botCount));
        if (eff <= 0) return 0;
        int base = 100 + (eff - 1) * 50; // 1 bot: 20s, 2 bots: 13.3s, 4 bots: 8s, 8 bots: 4.4s
        return overdrive ? base * 2 : base;
    }

    public static float computeSecondsPerRun(int botCount, boolean overdrive) {
        int rate = computeProgressPerTick(botCount, overdrive);
        if (rate <= 0) return 0.0F;
        return (MAX_PROGRESS / (float) rate) / 20.0F;
    }

    public boolean isMatchingKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item req = resolveRequiredKeyItem();
        return req != Items.AIR && stack.is(req);
    }

    private Item resolveRequiredKeyItem() {
        DomainConfig.DomainDefinition def = domainId.isEmpty() ? null : DomainConfig.getDomain(domainId);
        int effectiveTier = DomainConfig.clampTier(def, tier);
        String id = "simcreative:domain_key_" + effectiveTier;
        if (def != null) {
            DomainConfig.DifficultyDef diff = def.difficultyForTier(effectiveTier);
            if (diff != null && diff.ticket_item != null && !diff.ticket_item.isBlank()) {
                id = diff.ticket_item;
            }
        }
        ResourceLocation loc = ResourceLocation.tryParse(id);
        return loc == null ? Items.AIR : BuiltInRegistries.ITEM.get(loc);
    }

    public void openScreen(ServerPlayer player) {
        if (player == null || !(level instanceof ServerLevel sl)) return;
        refreshNearbyScan(sl);
        List<DomainLobbyPayload.DomainView> domainViews = new ArrayList<>();
        for (DomainConfig.DomainDefinition def : DomainConfig.allDomains().values()) {
            if (def.category == DomainConfig.DomainCategory.ENDLESS) continue;
            domainViews.add(DomainLobbyPayload.buildDomainView(def, "simcreative:auto_domain_gate"));
        }

        PacketDistributor.sendToPlayer(player, new AutoDomainPayload.OpenScreen(
                worldPosition,
                List.copyOf(domainViews),
                domainId,
                tier,
                enabled,
                status,
                syncedBots,
                syncedKeys,
                energy.getEnergyStored(),
                progressPct(),
                totalRuns));
    }

    public void applyConfigure(ServerPlayer actor, String newDomainId, int newTier, boolean newEnabled) {
        if (!(level instanceof ServerLevel sl)) return;
        DomainConfig.DomainDefinition def = (newDomainId == null || newDomainId.isBlank())
                ? null : DomainConfig.getDomain(newDomainId);
        if (def == null || def.category == DomainConfig.DomainCategory.ENDLESS) {
            this.enabled = false;
            this.status = STATUS_IDLE;
            this.progress = 0;
            if (!this.pendingKeysPaid) {
                this.pendingOutputs = null;
            }
            syncToClients(sl, false);
            return;
        }

        int effectiveTier = DomainConfig.clampTier(def, newTier);
        boolean changedTarget = !def.id.equals(this.domainId) || effectiveTier != this.tier;
        this.domainId = def.id;
        this.domainName = def.name;
        this.tier = effectiveTier;
        this.enabled = newEnabled;
        this.bossDomain = (def.category == DomainConfig.DomainCategory.BOSS);
        this.bossEntityId = resolveBossEntityId(def, effectiveTier);
        this.previewItemId = resolvePreviewItemId(def, effectiveTier);
        if (changedTarget) {
            this.progress = 0;
            if (!this.pendingKeysPaid) {
                this.pendingOutputs = null;
            }
        }
        refreshNearbyScan(sl);
        if (!newEnabled) {
            this.status = STATUS_IDLE;
            syncToClients(sl, false);
            if (actor != null) {
                actor.displayClientMessage(
                        Component.translatable("message.simcreative.auto_gate.paused", domainName)
                                .withStyle(ChatFormatting.YELLOW),
                        true);
            }
        } else {
            syncToClients(sl, syncedBots > 0 && syncedKeys >= resolveRequiredKeyCount());
            if (actor != null) {
                actor.displayClientMessage(
                        Component.translatable("message.simcreative.auto_gate.configured",
                                        domainName, DomainInstance.romanTier(effectiveTier), syncedBots)
                                .withStyle(ChatFormatting.AQUA),
                        true);
            }
        }
    }

    public void toggleEnabled(ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        if (domainId.isEmpty()) {
            openScreen(actor);
            return;
        }
        applyConfigure(actor, domainId, tier, !enabled);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AutoDomainGateBlockEntity be) {
        be.animTicks++;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutoDomainGateBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.tickServer(sl);
    }

    private void tickServer(ServerLevel sl) {
        animTicks++;
        if (!proxiesVerified) {
            proxiesVerified = true;
            if (getBlockState().hasProperty(AutoDomainGateBlock.FACING)) {
                DomainProxyBlock.ensureGateProxies(sl, worldPosition, getBlockState().getValue(AutoDomainGateBlock.FACING));
            }
        }

        boolean shouldRescan = (scanCooldown <= 0);
        if (shouldRescan) {
            scanCooldown = 20;
            refreshNearbyScan(sl);
        } else {
            scanCooldown--;
        }

        // 0. Flush any pending key refunds FIRST, completely isolated from reward outputs / totalRuns / effects
        if (pendingKeyRefunds != null && !pendingKeyRefunds.isEmpty()) {
            List<ItemStack> remainingRefunds = new ArrayList<>();
            boolean refundChanged = false;
            for (ItemStack refund : pendingKeyRefunds) {
                if (refund == null || refund.isEmpty()) {
                    refundChanged = true;
                    continue;
                }
                int before = refund.getCount();
                ItemStack rem = keyBuffer.insertItem(0, refund.copy(), false);
                for (BlockPos p : cachedContainers) {
                    if (rem.isEmpty()) break;
                    IItemHandler h = getContainerHandler(sl, p);
                    if (h == null) continue;
                    rem = ItemHandlerHelper.insertItemStacked(h, rem, false);
                }
                if (rem.getCount() != before) refundChanged = true;
                if (!rem.isEmpty()) {
                    remainingRefunds.add(rem);
                }
            }
            if (remainingRefunds.isEmpty()) {
                pendingKeyRefunds = null;
                setChanged();
                refreshNearbyScan(sl);
            } else {
                pendingKeyRefunds = remainingRefunds;
                if (refundChanged) setChanged();
                syncedOverdrive = false;
                updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
                return;
            }
        }

        // Always flush already-paid pending outputs independently of current enabled/config state
        if (pendingOutputs != null && pendingKeysPaid) {
            if (canFitAcrossNearby(sl, cachedContainers, pendingOutputs)) {
                List<ItemStack> leftover = insertAcrossNearby(sl, cachedContainers, pendingOutputs);
                if (!leftover.isEmpty()) {
                    pendingOutputs = leftover;
                    setChanged();
                    syncedOverdrive = false;
                    updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
                    return;
                }
                pendingOutputs = null;
                pendingKeysPaid = false;
                progress = 0;
                totalRuns++;
                refreshNearbyScan(sl);
                onRunCompleteEffects(sl);
                updateRuntimeState(sl, enabled ? STATUS_RUNNING : STATUS_IDLE, enabled);
            } else {
                syncedOverdrive = false;
                updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
            }
            return;
        }

        if (!enabled || domainId.isEmpty()) {
            syncedOverdrive = false;
            updateRuntimeState(sl, STATUS_IDLE, false);
            return;
        }

        DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
        if (def == null || def.category == DomainConfig.DomainCategory.ENDLESS) {
            enabled = false;
            syncedOverdrive = false;
            progress = 0;
            if (!pendingKeysPaid) {
                pendingOutputs = null;
            }
            updateRuntimeState(sl, STATUS_IDLE, false);
            return;
        }

        int effectiveTier = DomainConfig.clampTier(def, tier);
        if (syncedBots <= 0) {
            syncedOverdrive = false;
            updateRuntimeState(sl, STATUS_NO_BOT, false);
            return;
        }

        // If waiting for nearby containers to have room for unpaid rolled loot, try flushing cleanly
        int requiredKeys = resolveRequiredKeyCount();
        if (pendingOutputs != null) {
            if (canFitAcrossNearby(sl, cachedContainers, pendingOutputs)) {
                if (!consumeRequiredKeys(sl, requiredKeys)) {
                    pendingOutputs = null;
                    pendingKeysPaid = false;
                    progress = 0;
                    syncedOverdrive = false;
                    updateRuntimeState(sl, STATUS_NO_KEY, false);
                    return;
                }
                pendingKeysPaid = true;
                List<ItemStack> leftover = insertAcrossNearby(sl, cachedContainers, pendingOutputs);
                if (!leftover.isEmpty()) {
                    pendingOutputs = leftover;
                    setChanged();
                    syncedOverdrive = false;
                    updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
                    return;
                }
                pendingOutputs = null;
                pendingKeysPaid = false;
                progress = 0;
                totalRuns++;
                refreshNearbyScan(sl);
                onRunCompleteEffects(sl);
                updateRuntimeState(sl, STATUS_RUNNING, true);
            } else {
                syncedOverdrive = false;
                updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
            }
            return;
        }

        if (resolveRequiredKeyItem() == Items.AIR || syncedKeys < requiredKeys) {
            if (progress > 0) {
                progress = 0;
                setChanged();
            }
            syncedOverdrive = false;
            updateRuntimeState(sl, STATUS_NO_KEY, false);
            return;
        }

        // Optional FE overdrive: 2x speed when >= 2,000 FE/t is supplied
        boolean overdrive = energy.getEnergyStored() >= OVERDRIVE_FE_PER_TICK;
        if (overdrive) {
            energy.consumeInternal(OVERDRIVE_FE_PER_TICK);
        }
        syncedOverdrive = overdrive;

        int rate = computeProgressPerTick(syncedBots, overdrive);
        progress += rate;
        setChanged();

        // Subtle robot-dispatch particles flying from a bot container into the portal doorway
        if (animTicks % 10 == 0 && !cachedBotContainers.isEmpty()) {
            BlockPos src = cachedBotContainers.get((animTicks / 10) % cachedBotContainers.size());
            double sx = src.getX() + 0.5;
            double sy = src.getY() + 0.9;
            double sz = src.getZ() + 0.5;
            double gx = worldPosition.getX() + 0.5;
            double gy = worldPosition.getY() + 1.75;
            double gz = worldPosition.getZ() + 0.5;
            for (int step = 1; step <= 4; step++) {
                double t = step / 5.0;
                double px = sx + (gx - sx) * t;
                double py = sy + (gy - sy) * t + Math.sin(t * Math.PI) * 0.45;
                double pz = sz + (gz - sz) * t;
                sl.sendParticles(ParticleTypes.END_ROD, px, py, pz, 1, 0.02, 0.02, 0.02, 0.0);
            }
        }

        if (progress >= MAX_PROGRESS) {
            int stars = computeStarRating(syncedBots);
            List<ItemStack> rolled = DomainLootGenerator.generateDirectClearRewards(
                    def, effectiveTier, stars, 0, sl.getRandom());
            refreshNearbyScan(sl);
            if (canFitAcrossNearby(sl, cachedContainers, rolled)) {
                if (consumeRequiredKeys(sl, requiredKeys)) {
                    List<ItemStack> leftover = insertAcrossNearby(sl, cachedContainers, rolled);
                    if (!leftover.isEmpty()) {
                        pendingOutputs = leftover;
                        pendingKeysPaid = true;
                        progress = MAX_PROGRESS;
                        setChanged();
                        updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
                    } else {
                        progress = 0;
                        totalRuns++;
                        refreshNearbyScan(sl);
                        onRunCompleteEffects(sl);
                        updateRuntimeState(sl, STATUS_RUNNING, true);
                    }
                } else {
                    progress = 0;
                    updateRuntimeState(sl, STATUS_NO_KEY, false);
                }
            } else {
                pendingOutputs = rolled;
                pendingKeysPaid = false;
                progress = MAX_PROGRESS;
                setChanged();
                updateRuntimeState(sl, STATUS_OUTPUT_FULL, false);
            }
        } else {
            updateRuntimeState(sl, STATUS_RUNNING, true);
        }
    }

    private void onRunCompleteEffects(ServerLevel sl) {
        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 1.75;
        double cz = worldPosition.getZ() + 0.5;
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy, cz, 8, 0.65, 0.9, 0.35, 0.02);
        sl.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 10, 0.55, 0.85, 0.25, 0.04);
        sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.55F, 1.25F);
    }

    private void updateRuntimeState(ServerLevel sl, int newStatus, boolean active) {
        boolean changed = (this.status != newStatus);
        this.status = newStatus;
        BlockState state = getBlockState();
        boolean blockChanged = state.hasProperty(AutoDomainGateBlock.ACTIVE)
                && state.getValue(AutoDomainGateBlock.ACTIVE) != active;
        if (blockChanged) {
            sl.setBlock(worldPosition, state.setValue(AutoDomainGateBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
        // Sync to clients on status transition or every 20 ticks while active so 3D overlay stays live
        if (changed || blockChanged || (animTicks % 20 == 0)) {
            syncToClients(sl, active);
        }
    }

    private void syncToClients(ServerLevel sl, boolean active) {
        BlockState state = getBlockState();
        if (state.hasProperty(AutoDomainGateBlock.ACTIVE) && state.getValue(AutoDomainGateBlock.ACTIVE) != active) {
            state = state.setValue(AutoDomainGateBlock.ACTIVE, active);
            sl.setBlock(worldPosition, state, Block.UPDATE_ALL);
        }
        setChanged();
        sl.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    private void refreshNearbyScan(ServerLevel sl) {
        cachedContainers.clear();
        cachedBotContainers.clear();

        int botsFound = 0;
        int keysFound = 0;
        Item botItem = ModRegistry.DOMAIN_BOT.get();
        Item reqKey = resolveRequiredKeyItem();

        ItemStack buf = keyBuffer.getStackInSlot(0);
        if (!buf.isEmpty() && reqKey != Items.AIR && buf.is(reqKey)) {
            keysFound += buf.getCount();
        }

        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> foundPositions = new ArrayList<>();
        for (int dy = SCAN_MIN_Y; dy <= SCAN_MAX_Y; dy++) {
            for (int dx = -SCAN_RADIUS_XZ; dx <= SCAN_RADIUS_XZ; dx++) {
                for (int dz = -SCAN_RADIUS_XZ; dz <= SCAN_RADIUS_XZ; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos p = worldPosition.offset(dx, dy, dz);
                    if (!sl.isLoaded(p)) continue;

                    // Deduplicate vanilla double chests so bots & keys are never double-counted
                    BlockState bs = sl.getBlockState(p);
                    if (bs.getBlock() instanceof ChestBlock && bs.hasProperty(ChestBlock.TYPE)) {
                        ChestType ctype = bs.getValue(ChestBlock.TYPE);
                        if (ctype == ChestType.RIGHT) {
                            BlockPos leftHalf = p.relative(ChestBlock.getConnectedDirection(bs));
                            if (isWithinScanBox(leftHalf)) {
                                continue;
                            }
                        }
                    }

                    IItemHandler handler = getContainerHandler(sl, p);
                    if (handler == null || handler.getSlots() <= 0) continue;
                    if (!seen.add(p.immutable())) continue;
                    foundPositions.add(p.immutable());
                }
            }
        }

        // Nearest containers first for clean priority
        foundPositions.sort(Comparator.comparingDouble(p -> p.distSqr(worldPosition)));

        for (BlockPos p : foundPositions) {
            IItemHandler handler = getContainerHandler(sl, p);
            if (handler == null) continue;
            cachedContainers.add(p);
            boolean hasBotHere = false;
            int slots = handler.getSlots();
            for (int i = 0; i < slots; i++) {
                ItemStack s = handler.getStackInSlot(i);
                if (s.isEmpty()) continue;
                if (s.is(botItem)) {
                    botsFound += s.getCount();
                    hasBotHere = true;
                }
                if (reqKey != Items.AIR && s.is(reqKey)) {
                    keysFound += s.getCount();
                }
            }
            if (hasBotHere) {
                cachedBotContainers.add(p);
            }
        }

        this.syncedBots = botsFound;
        this.syncedKeys = keysFound;
    }

    private boolean isWithinScanBox(BlockPos p) {
        int dx = p.getX() - worldPosition.getX();
        int dy = p.getY() - worldPosition.getY();
        int dz = p.getZ() - worldPosition.getZ();
        return Math.abs(dx) <= SCAN_RADIUS_XZ && Math.abs(dz) <= SCAN_RADIUS_XZ
                && dy >= SCAN_MIN_Y && dy <= SCAN_MAX_Y;
    }

    private static IItemHandler getContainerHandler(ServerLevel sl, BlockPos pos) {
        BlockEntity be = sl.getBlockEntity(pos);
        if (be instanceof AutoDomainGateBlockEntity || be instanceof DomainSimulatorBlockEntity) {
            return null;
        }
        IItemHandler h = sl.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (h != null) return h;
        return sl.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
    }

    private int resolveRequiredKeyCount() {
        if (domainId.isEmpty()) return 1;
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
        if (def == null) return 1;
        int effTier = DomainConfig.clampTier(def, tier);
        DomainConfig.DifficultyDef diff = def.difficultyForTier(effTier);
        return (diff != null && diff.ticket_count > 0) ? diff.ticket_count : 1;
    }

    private record ExtractedKey(IItemHandler handler, int slot, ItemStack stack) { }

    /**
     * Atomically verifies and consumes the full configured ticket_count across internal buffer and nearby containers.
     * Tracks every extracted stack and immediately rolls back (refunds) if actual extraction falls short.
     */
    private boolean consumeRequiredKeys(ServerLevel sl, int requiredCount) {
        int needed = Math.max(1, requiredCount);
        Item reqKey = resolveRequiredKeyItem();
        if (reqKey == Items.AIR) return false;

        // Pass 1 (simulate): verify enough extractable keys exist before taking any
        int available = 0;
        ItemStack buf = keyBuffer.getStackInSlot(0);
        if (!buf.isEmpty() && buf.is(reqKey)) {
            available += keyBuffer.extractItem(0, needed, true).getCount();
        }
        for (BlockPos p : cachedContainers) {
            if (available >= needed) break;
            IItemHandler handler = getContainerHandler(sl, p);
            if (handler == null) continue;
            int slots = handler.getSlots();
            for (int i = 0; i < slots && available < needed; i++) {
                ItemStack s = handler.getStackInSlot(i);
                if (!s.isEmpty() && s.is(reqKey)) {
                    available += handler.extractItem(i, needed - available, true).getCount();
                }
            }
        }
        if (available < needed) return false;

        // Pass 2 (real): extract exact needed count while recording every taken stack for rollback
        int remaining = needed;
        List<ExtractedKey> taken = new ArrayList<>();
        buf = keyBuffer.getStackInSlot(0);
        if (!buf.isEmpty() && buf.is(reqKey)) {
            ItemStack extracted = keyBuffer.extractItem(0, remaining, false);
            if (!extracted.isEmpty()) {
                taken.add(new ExtractedKey(keyBuffer, 0, extracted.copy()));
                remaining -= extracted.getCount();
            }
        }
        for (BlockPos p : cachedContainers) {
            if (remaining <= 0) break;
            IItemHandler handler = getContainerHandler(sl, p);
            if (handler == null) continue;
            int slots = handler.getSlots();
            for (int i = 0; i < slots && remaining > 0; i++) {
                ItemStack s = handler.getStackInSlot(i);
                if (!s.isEmpty() && s.is(reqKey)) {
                    ItemStack extracted = handler.extractItem(i, remaining, false);
                    if (!extracted.isEmpty()) {
                        taken.add(new ExtractedKey(handler, i, extracted.copy()));
                        remaining -= extracted.getCount();
                    }
                }
            }
        }
        if (remaining <= 0) {
            return true;
        }

        // Rollback: actual extraction fell short; refund every extracted key back to its source container
        List<ItemStack> unrefunded = new ArrayList<>();
        for (ExtractedKey entry : taken) {
            ItemStack rem = entry.handler().insertItem(entry.slot(), entry.stack().copy(), false);
            if (!rem.isEmpty()) {
                rem = ItemHandlerHelper.insertItemStacked(entry.handler(), rem, false);
            }
            if (!rem.isEmpty() && entry.handler() != keyBuffer) {
                rem = keyBuffer.insertItem(0, rem, false);
            }
            if (!rem.isEmpty()) {
                unrefunded.add(rem);
            }
        }
        if (!unrefunded.isEmpty()) {
            // Queue unrefunded keys ONLY in dedicated persistent pendingKeyRefunds (never mix with pendingOutputs)
            if (pendingKeyRefunds == null) {
                pendingKeyRefunds = new ArrayList<>(unrefunded);
            } else {
                pendingKeyRefunds.addAll(unrefunded);
            }
            setChanged();
        }
        return false;
    }

    /**
     * Simulates insertion of all drop stacks using native IItemHandler.insertItem(..., true),
     * respecting modded container filters, stack limits, and cumulative slot occupancy across the batch.
     */
    private static boolean canFitAcrossNearby(ServerLevel sl, List<BlockPos> containers, List<ItemStack> drops) {
        if (drops == null || drops.isEmpty()) return true;
        if (containers.isEmpty()) return false;

        List<IItemHandler> handlers = new ArrayList<>();
        List<ItemStack[]> virtualAdded = new ArrayList<>();
        for (BlockPos p : containers) {
            IItemHandler h = getContainerHandler(sl, p);
            if (h == null || h.getSlots() <= 0) continue;
            handlers.add(h);
            ItemStack[] arr = new ItemStack[h.getSlots()];
            java.util.Arrays.fill(arr, ItemStack.EMPTY);
            virtualAdded.add(arr);
        }
        if (handlers.isEmpty()) return false;

        for (ItemStack drop : drops) {
            if (drop == null || drop.isEmpty()) continue;
            ItemStack rem = drop.copy();

            // Pass 1: stack onto existing matching stacks (real or previously virtually added)
            for (int hi = 0; hi < handlers.size() && !rem.isEmpty(); hi++) {
                IItemHandler h = handlers.get(hi);
                ItemStack[] added = virtualAdded.get(hi);
                int slots = h.getSlots();
                for (int slot = 0; slot < slots && !rem.isEmpty(); slot++) {
                    ItemStack real = h.getStackInSlot(slot);
                    ItemStack virt = added[slot];
                    if (real.isEmpty() && virt.isEmpty()) continue;
                    ItemStack ref = !virt.isEmpty() ? virt : real;
                    if (!ItemStack.isSameItemSameComponents(ref, rem)) continue;
                    rem = trySimulateIntoSlot(h, slot, added, rem);
                }
            }

            // Pass 2: place into empty slots via real IItemHandler.insertItem(..., true)
            for (int hi = 0; hi < handlers.size() && !rem.isEmpty(); hi++) {
                IItemHandler h = handlers.get(hi);
                ItemStack[] added = virtualAdded.get(hi);
                int slots = h.getSlots();
                for (int slot = 0; slot < slots && !rem.isEmpty(); slot++) {
                    if (!h.getStackInSlot(slot).isEmpty() || !added[slot].isEmpty()) continue;
                    rem = trySimulateIntoSlot(h, slot, added, rem);
                }
            }

            if (!rem.isEmpty()) return false;
        }
        return true;
    }

    private static ItemStack trySimulateIntoSlot(IItemHandler h, int slot, ItemStack[] added, ItemStack rem) {
        ItemStack virt = added[slot];
        int alreadyAdded = virt.isEmpty() ? 0 : virt.getCount();
        ItemStack totalProbe = rem.copyWithCount(alreadyAdded + rem.getCount());
        ItemStack after = h.insertItem(slot, totalProbe, true);
        int totalAccepted = totalProbe.getCount() - after.getCount();
        int newlyAccepted = Math.max(0, totalAccepted - alreadyAdded);
        if (newlyAccepted <= 0) return rem;

        if (virt.isEmpty()) {
            added[slot] = rem.copyWithCount(newlyAccepted);
        } else {
            virt.grow(newlyAccepted);
        }
        ItemStack leftover = rem.copy();
        leftover.shrink(newlyAccepted);
        return leftover;
    }

    /** Inserts rewards into nearby containers via native IItemHandler and returns any uninserted remainder (never drops). */
    private List<ItemStack> insertAcrossNearby(ServerLevel sl, List<BlockPos> containers, List<ItemStack> drops) {
        List<ItemStack> leftovers = new ArrayList<>();
        if (drops == null || drops.isEmpty()) return leftovers;
        for (ItemStack drop : drops) {
            if (drop == null || drop.isEmpty()) continue;
            ItemStack rem = drop.copy();
            for (BlockPos p : containers) {
                if (rem.isEmpty()) break;
                IItemHandler h = getContainerHandler(sl, p);
                if (h == null) continue;
                rem = ItemHandlerHelper.insertItemStacked(h, rem, false);
            }
            if (!rem.isEmpty()) {
                leftovers.add(rem);
            }
        }
        return leftovers;
    }

    private static String resolveBossEntityId(DomainConfig.DomainDefinition def, int tier) {
        if (def == null || def.category != DomainConfig.DomainCategory.BOSS) return "";
        DomainConfig.DifficultyDef diff = def.difficultyForTier(tier);
        if (diff == null || diff.waves == null) return "";
        String fallback = "";
        for (DomainConfig.WaveDef w : diff.waves) {
            if (w == null || w.spawns == null) continue;
            for (DomainConfig.SpawnEntry s : w.spawns) {
                if (s == null || s.entity == null || s.entity.isBlank()) continue;
                if (s.boss) return s.entity;
                fallback = s.entity;
            }
        }
        return fallback;
    }

    private static String resolvePreviewItemId(DomainConfig.DomainDefinition def, int tier) {
        if (def == null) return "";
        if (def.artifact_sets != null && !def.artifact_sets.isEmpty()) {
            return DomainLootGenerator.previewItemForSet(def.artifact_sets.get(0), tier);
        }
        return def.icon == null ? "" : def.icon;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("domainId", domainId);
        tag.putString("domainName", domainName);
        tag.putInt("tier", tier);
        tag.putBoolean("enabled", enabled);
        tag.putBoolean("bossDomain", bossDomain);
        tag.putString("bossEntityId", bossEntityId);
        tag.putString("previewItemId", previewItemId);
        tag.putInt("progress", progress);
        tag.putInt("status", status);
        tag.putInt("totalRuns", totalRuns);
        tag.putInt("syncedBots", syncedBots);
        tag.putInt("syncedKeys", syncedKeys);
        tag.putBoolean("syncedOverdrive", syncedOverdrive);
        tag.put("keyBuf", keyBuffer.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("pendingKeysPaid", pendingKeysPaid);
        if (pendingOutputs != null && !pendingOutputs.isEmpty()) {
            net.minecraft.nbt.ListTag pendList = new net.minecraft.nbt.ListTag();
            for (ItemStack st : pendingOutputs) {
                if (st != null && !st.isEmpty()) {
                    pendList.add(st.saveOptional(registries));
                }
            }
            if (!pendList.isEmpty()) {
                tag.put("pendingOutputs", pendList);
            }
        }
        if (pendingKeyRefunds != null && !pendingKeyRefunds.isEmpty()) {
            net.minecraft.nbt.ListTag refundList = new net.minecraft.nbt.ListTag();
            for (ItemStack st : pendingKeyRefunds) {
                if (st != null && !st.isEmpty()) {
                    refundList.add(st.saveOptional(registries));
                }
            }
            if (!refundList.isEmpty()) {
                tag.put("pendingKeyRefunds", refundList);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        domainId = tag.getString("domainId");
        domainName = tag.getString("domainName");
        tier = Math.max(1, Math.min(5, tag.contains("tier") ? tag.getInt("tier") : 1));
        enabled = tag.getBoolean("enabled");
        bossDomain = tag.getBoolean("bossDomain");
        bossEntityId = tag.getString("bossEntityId");
        previewItemId = tag.getString("previewItemId");
        progress = Math.max(0, Math.min(MAX_PROGRESS, tag.getInt("progress")));
        status = tag.getInt("status");
        totalRuns = Math.max(0, tag.getInt("totalRuns"));
        syncedBots = Math.max(0, tag.getInt("syncedBots"));
        syncedKeys = Math.max(0, tag.getInt("syncedKeys"));
        syncedOverdrive = tag.getBoolean("syncedOverdrive");
        if (tag.contains("keyBuf")) keyBuffer.deserializeNBT(registries, tag.getCompound("keyBuf"));
        energy.setStored(tag.getInt("energy"));
        pendingKeysPaid = tag.getBoolean("pendingKeysPaid");
        if (tag.contains("pendingOutputs", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag pendList = tag.getList("pendingOutputs", net.minecraft.nbt.Tag.TAG_COMPOUND);
            List<ItemStack> restored = new ArrayList<>();
            for (int i = 0; i < pendList.size(); i++) {
                ItemStack st = ItemStack.parseOptional(registries, pendList.getCompound(i));
                if (!st.isEmpty()) restored.add(st);
            }
            pendingOutputs = restored.isEmpty() ? null : restored;
        } else {
            pendingOutputs = null;
            pendingKeysPaid = false;
        }
        if (tag.contains("pendingKeyRefunds", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag refundList = tag.getList("pendingKeyRefunds", net.minecraft.nbt.Tag.TAG_COMPOUND);
            List<ItemStack> restored = new ArrayList<>();
            for (int i = 0; i < refundList.size(); i++) {
                ItemStack st = ItemStack.parseOptional(registries, refundList.getCompound(i));
                if (!st.isEmpty()) restored.add(st);
            }
            pendingKeyRefunds = restored.isEmpty() ? null : restored;
        } else {
            pendingKeyRefunds = null;
        }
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

    private final class GateEnergyStorage extends EnergyStorage {
        GateEnergyStorage(int capacity, int maxReceive) {
            super(capacity, maxReceive, 0, 0);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int accepted = super.receiveEnergy(toReceive, simulate);
            if (!simulate && accepted > 0) setChanged();
            return accepted;
        }

        void consumeInternal(int amount) {
            this.energy = Math.max(0, this.energy - amount);
        }

        void setStored(int amount) {
            this.energy = Math.max(0, Math.min(this.capacity, amount));
        }
    }
}
