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
            this.pendingOutputs = null;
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
            this.pendingOutputs = null;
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
            syncToClients(sl, syncedBots > 0 && syncedKeys > 0);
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
            pendingOutputs = null;
            updateRuntimeState(sl, STATUS_IDLE, false);
            return;
        }

        int effectiveTier = DomainConfig.clampTier(def, tier);
        if (syncedBots <= 0) {
            syncedOverdrive = false;
            updateRuntimeState(sl, STATUS_NO_BOT, false);
            return;
        }

        // If waiting for nearby containers to have room for finished loot, try flushing cleanly
        if (pendingOutputs != null) {
            if (canFitAcrossNearby(sl, cachedContainers, pendingOutputs)) {
                if (!consumeOneMatchingKey(sl)) {
                    pendingOutputs = null;
                    progress = 0;
                    syncedOverdrive = false;
                    updateRuntimeState(sl, STATUS_NO_KEY, false);
                    return;
                }
                insertAcrossNearby(sl, cachedContainers, pendingOutputs);
                pendingOutputs = null;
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

        if (syncedKeys <= 0) {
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
                if (consumeOneMatchingKey(sl)) {
                    insertAcrossNearby(sl, cachedContainers, rolled);
                    progress = 0;
                    totalRuns++;
                    refreshNearbyScan(sl);
                    onRunCompleteEffects(sl);
                    updateRuntimeState(sl, STATUS_RUNNING, true);
                } else {
                    progress = 0;
                    updateRuntimeState(sl, STATUS_NO_KEY, false);
                }
            } else {
                pendingOutputs = rolled;
                progress = MAX_PROGRESS;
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

    private boolean consumeOneMatchingKey(ServerLevel sl) {
        Item reqKey = resolveRequiredKeyItem();
        if (reqKey == Items.AIR) return true;

        // 1. Try internal key buffer first
        ItemStack buf = keyBuffer.getStackInSlot(0);
        if (!buf.isEmpty() && buf.is(reqKey)) {
            ItemStack extracted = keyBuffer.extractItem(0, 1, false);
            if (!extracted.isEmpty()) return true;
        }

        // 2. Pull 1 key from nearby containers
        for (BlockPos p : cachedContainers) {
            IItemHandler handler = getContainerHandler(sl, p);
            if (handler == null) continue;
            int slots = handler.getSlots();
            for (int i = 0; i < slots; i++) {
                ItemStack s = handler.getStackInSlot(i);
                if (!s.isEmpty() && s.is(reqKey)) {
                    ItemStack extracted = handler.extractItem(i, 1, false);
                    if (!extracted.isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Accurately simulates whether every drop stack fits across the nearby containers combined. */
    private static boolean canFitAcrossNearby(ServerLevel sl, List<BlockPos> containers, List<ItemStack> drops) {
        if (drops == null || drops.isEmpty()) return true;
        if (containers.isEmpty()) return false;

        List<ItemStack> virtualSlots = new ArrayList<>();
        List<Integer> virtualLimits = new ArrayList<>();
        for (BlockPos p : containers) {
            IItemHandler h = getContainerHandler(sl, p);
            if (h == null) continue;
            int n = h.getSlots();
            for (int i = 0; i < n; i++) {
                virtualSlots.add(h.getStackInSlot(i).copy());
                virtualLimits.add(h.getSlotLimit(i));
            }
        }
        if (virtualSlots.isEmpty()) return false;

        for (ItemStack drop : drops) {
            if (drop == null || drop.isEmpty()) continue;
            int remaining = drop.getCount();
            int itemMax = Math.max(1, drop.getMaxStackSize());
            // Pass 1: stack into existing matching stacks
            for (int i = 0; i < virtualSlots.size() && remaining > 0; i++) {
                ItemStack cur = virtualSlots.get(i);
                int limit = Math.min(itemMax, Math.max(1, virtualLimits.get(i)));
                if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, drop) && cur.getCount() < limit) {
                    int add = Math.min(remaining, limit - cur.getCount());
                    cur.grow(add);
                    remaining -= add;
                }
            }
            // Pass 2: occupy empty slots
            for (int i = 0; i < virtualSlots.size() && remaining > 0; i++) {
                if (virtualSlots.get(i).isEmpty()) {
                    int limit = Math.min(itemMax, Math.max(1, virtualLimits.get(i)));
                    int add = Math.min(remaining, limit);
                    virtualSlots.set(i, drop.copyWithCount(add));
                    remaining -= add;
                }
            }
            if (remaining > 0) return false;
        }
        return true;
    }

    private void insertAcrossNearby(ServerLevel sl, List<BlockPos> containers, List<ItemStack> drops) {
        if (drops == null || drops.isEmpty()) return;
        for (ItemStack drop : drops) {
            if (drop == null || drop.isEmpty()) continue;
            ItemStack rem = drop.copy();
            for (BlockPos p : containers) {
                if (rem.isEmpty()) break;
                IItemHandler h = getContainerHandler(sl, p);
                if (h == null) continue;
                rem = ItemHandlerHelper.insertItemStacked(h, rem, false);
            }
            // Safety fallback: never void any item if a modded container rejects a specific item type
            if (!rem.isEmpty()) {
                Containers.dropItemStack(sl, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0,
                        worldPosition.getZ() + 0.5, rem);
            }
        }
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
        pendingOutputs = null;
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
