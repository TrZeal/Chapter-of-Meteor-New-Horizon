package dev.simcreative.domain;

import dev.simcreative.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * BlockEntity driving the Genshin-style white marble Astral Domain Gate:
 * - IDLE: closed white carved double stone doors.
 * - ARMED: domain + party selected, awaiting leader right-click with matching tier key.
 * - COLLAPSING (36 ticks): doors implode inward to center singularity, then burst into a tier-colored curtain.
 * - OPEN (up to 45s): shimmering tier-colored curtain (+ 3D Boss hologram for Boss domains);
 *   teleports the party ONLY when EVERY expected party member steps inside the doorway curtain together.
 */
public final class DomainGateBlockEntity extends BlockEntity {
    public static final int STATE_IDLE = 0;
    public static final int STATE_ARMED = 1;
    public static final int STATE_COLLAPSING = 2;
    public static final int STATE_OPEN = 3;

    public static final int COLLAPSE_DURATION_TICKS = 36;
    public static final int ARMED_TIMEOUT_TICKS = 60 * 20;
    public static final int OPEN_TIMEOUT_TICKS = 45 * 20;

    private int gateState = STATE_IDLE;
    private int animTicks = 0;
    private int stateTimeoutTicks = 0;

    private String domainId = "";
    private String domainName = "";
    private int tier = 1;
    private boolean bossDomain = false;
    private String bossEntityId = "";
    private String previewItemId = "";

    private UUID leaderId = null;
    private final List<UUID> expectedParty = new ArrayList<>();
    private final Set<UUID> enteredMembers = new HashSet<>();
    private int syncedEnteredCount = 0;
    private int syncedExpectedCount = 0;
    private boolean proxiesVerified = false;

    public DomainGateBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DOMAIN_GATE_BE.get(), pos, state);
    }

    public int gateState() { return gateState; }
    public int animTicks() { return animTicks; }
    public String domainId() { return domainId; }
    public String domainName() { return domainName; }
    public int tier() { return tier; }
    public boolean isBossDomain() { return bossDomain; }
    public String bossEntityId() { return bossEntityId; }
    public String previewItemId() { return previewItemId; }
    public int enteredCount() { return syncedEnteredCount; }
    public int expectedCount() { return syncedExpectedCount; }
    public boolean isOpen() { return gateState == STATE_OPEN; }

    public boolean canAcceptLaunch() {
        return !isRemoved() && level != null && level.isLoaded(worldPosition)
                && (gateState == STATE_IDLE || gateState == STATE_ARMED);
    }

    /**
     * Arms or immediately activates this gate for the selected domain, tier, and confirmed party.
     * If the leader carries the required tier key, starts the door-collapse animation immediately;
     * otherwise arms the gate and prompts the leader to right-click with the tier key.
     */
    public void armOrActivate(ServerPlayer leader, List<ServerPlayer> party, String domainId, int tier) {
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
        if (def == null || leader == null) return;
        if (!canAcceptLaunch()) {
            leader.displayClientMessage(
                    Component.literal("秘境之门当前不可启动，请等待光幕关闭或潜行右键重置。").withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        if (!DomainConfig.isTierAllowed(def, tier)) {
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.boss_tier_v_only").withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        this.domainId = def.id;
        this.domainName = def.name;
        this.tier = DomainConfig.clampTier(def, tier);
        this.bossDomain = (def.category == DomainConfig.DomainCategory.BOSS);
        this.bossEntityId = resolveBossEntityId(def, this.tier);
        this.previewItemId = resolvePreviewItemId(def, this.tier);
        this.leaderId = leader.getUUID();
        this.expectedParty.clear();
        for (ServerPlayer sp : party) {
            if (sp != null && sp.isAlive() && !expectedParty.contains(sp.getUUID())) {
                expectedParty.add(sp.getUUID());
            }
        }
        if (this.expectedParty.isEmpty()) this.expectedParty.add(leader.getUUID());
        this.enteredMembers.clear();
        this.syncedEnteredCount = 0;
        this.syncedExpectedCount = this.expectedParty.size();

        Item keyItem = requiredTicketItem(def, this.tier);
        if (keyItem == Items.AIR) {
            dev.simcreative.SimCreativeMod.LOGGER.error("[DomainGate] Invalid ticket item configured for domain {} tier {}", def.id, this.tier);
            leader.displayClientMessage(
                    Component.literal("该秘境配置的秘钥物品无效，已拒绝开启，请检查服务端配置。").withStyle(ChatFormatting.RED),
                    true);
            resetToIdle();
            return;
        }
        if (leader.isCreative() || hasTicket(leader, keyItem)) {
            startCollapseAnimation(leader);
        } else {
            this.gateState = STATE_ARMED;
            this.animTicks = 0;
            this.stateTimeoutTicks = ARMED_TIMEOUT_TICKS;
            syncBlockStateAndClients();
            leader.displayClientMessage(
                    Component.translatable("message.simcreative.domain.gate_armed",
                                    def.name, DomainInstance.romanTier(this.tier), keyItem.getDescription())
                            .withStyle(ChatFormatting.YELLOW),
                    true);
        }
    }

    /** Called when a player right-clicks this gate while holding a DomainKeyItem (simcreative:domain_key_1..5). */
    public boolean tryKeyActivate(ServerPlayer player, DomainKeyItem keyItem) {
        if (gateState == STATE_COLLAPSING || gateState == STATE_OPEN) return true;

        if (gateState == STATE_ARMED && !domainId.isEmpty()) {
            DomainConfig.DomainDefinition def = DomainConfig.getDomain(domainId);
            if (def != null) {
                Item req = requiredTicketItem(def, tier);
                if (req == keyItem || player.isCreative()) {
                    startCollapseAnimation(player);
                    return true;
                }
                player.displayClientMessage(
                        Component.translatable("message.simcreative.domain.gate_wrong_key",
                                req.getDescription()).withStyle(ChatFormatting.RED),
                        true);
                return true;
            }
        }

        // Quick re-activation using the gate's last remembered domain at this key's tier
        if (!domainId.isEmpty()) {
            DomainConfig.DomainDefinition remembered = DomainConfig.getDomain(domainId);
            if (remembered != null) {
                if (!DomainConfig.isTierAllowed(remembered, keyItem.tier())) {
                    player.displayClientMessage(
                            Component.translatable("message.simcreative.domain.boss_tier_v_only").withStyle(ChatFormatting.RED),
                            true);
                    return true;
                }
                armOrActivate(player, List.of(player), domainId, keyItem.tier());
                return true;
            }
        }
        return false;
    }

    public void cancelAndClose(ServerPlayer actor) {
        if (gateState == STATE_IDLE) return;
        resetToIdle();
        if (actor != null) {
            actor.displayClientMessage(
                    Component.translatable("message.simcreative.domain.gate_cancelled").withStyle(ChatFormatting.GRAY),
                    true);
        }
    }

    private void startCollapseAnimation(ServerPlayer actor) {
        this.gateState = STATE_COLLAPSING;
        this.animTicks = 0;
        this.stateTimeoutTicks = COLLAPSE_DURATION_TICKS;
        this.enteredMembers.clear();
        this.syncedEnteredCount = 0;
        this.syncedExpectedCount = Math.max(1, expectedParty.size());
        syncBlockStateAndClients();

        if (level instanceof ServerLevel sl) {
            sl.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.3F, 0.85F);
            sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2F, 1.1F);
        }
        if (actor != null) {
            actor.displayClientMessage(
                    Component.translatable("message.simcreative.domain.gate_activating",
                                    domainName, DomainInstance.romanTier(tier))
                            .withStyle(ChatFormatting.AQUA),
                    true);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DomainGateBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.tickServer(sl);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, DomainGateBlockEntity be) {
        if (be.gateState == STATE_COLLAPSING) {
            be.animTicks = Math.min(COLLAPSE_DURATION_TICKS, be.animTicks + 1);
        } else if (be.gateState == STATE_OPEN) {
            be.animTicks++;
        }
    }

    private void tickServer(ServerLevel sl) {
        if (!proxiesVerified) {
            proxiesVerified = true;
            if (getBlockState().hasProperty(DomainBlocks.DomainGateBlock.FACING)) {
                DomainProxyBlock.ensureGateProxies(sl, worldPosition, getBlockState().getValue(DomainBlocks.DomainGateBlock.FACING));
            }
        }
        if (gateState == STATE_IDLE) return;

        if (gateState == STATE_ARMED) {
            if (--stateTimeoutTicks <= 0) {
                resetToIdle();
            }
            return;
        }

        if (gateState == STATE_COLLAPSING) {
            animTicks++;
            double cx = worldPosition.getX() + 0.5;
            double cy = worldPosition.getY() + 1.8;
            double cz = worldPosition.getZ() + 0.5;

            // Phase A (0..23): inward collapsing astral particles
            if (animTicks <= 24) {
                double radius = Math.max(0.15, (1.0 - animTicks / 24.0) * 1.4);
                for (int i = 0; i < 4; i++) {
                    double angle = (animTicks * 0.45) + i * (Math.PI / 2.0);
                    double ox = Math.cos(angle) * radius;
                    double oy = Math.sin(angle) * radius * 1.15;
                    sl.sendParticles(ParticleTypes.END_ROD, cx + ox, cy + oy, cz, 1, -ox * 0.15, -oy * 0.15, 0.0, 0.04);
                }
            }
            // Implosion burst at tick 24 -> curtain expands
            if (animTicks == 24) {
                sl.playSound(null, worldPosition, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.65F, 1.35F);
                sl.sendParticles(ParticleTypes.FLASH, cx, cy, cz, 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 24, 0.8, 1.2, 0.3, 0.08);
            }
            if (animTicks >= COLLAPSE_DURATION_TICKS) {
                gateState = STATE_OPEN;
                animTicks = 0;
                stateTimeoutTicks = OPEN_TIMEOUT_TICKS;
                syncBlockStateAndClients();
                notifyPartyCurtainOpen(sl.getServer());
            }
            return;
        }

        if (gateState == STATE_OPEN) {
            animTicks++;
            if (--stateTimeoutTicks <= 0) {
                notifyPartyTimeout(sl.getServer());
                resetToIdle();
                return;
            }

            // Ambient portal sparkles
            if (animTicks % 4 == 0) {
                sl.sendParticles(ParticleTypes.END_ROD,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 1.8, worldPosition.getZ() + 0.5,
                        2, 0.75, 1.1, 0.2, 0.01);
            }

            // Check which expected party members have stepped inside the doorway curtain volume
            MinecraftServer server = sl.getServer();
            AABB portalBox = new AABB(
                    worldPosition.getX() - 0.85, worldPosition.getY() - 0.2, worldPosition.getZ() - 0.85,
                    worldPosition.getX() + 1.85, worldPosition.getY() + 3.6, worldPosition.getZ() + 1.85);

            Set<UUID> nowInside = new HashSet<>();
            List<ServerPlayer> readyPlayers = new ArrayList<>();
            int validExpected = 0;
            ServerPlayer leaderPlayer = null;

            for (UUID id : expectedParty) {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp == null || !sp.isAlive() || DomainManager.isInDomain(sp)) continue;
                validExpected++;
                if (id.equals(leaderId)) leaderPlayer = sp;
                if (sp.serverLevel() == sl && portalBox.intersects(sp.getBoundingBox())) {
                    nowInside.add(id);
                    readyPlayers.add(sp);
                }
            }

            if (validExpected == 0) {
                resetToIdle();
                return;
            }

            boolean changed = (nowInside.size() != syncedEnteredCount || validExpected != syncedExpectedCount);
            enteredMembers.clear();
            enteredMembers.addAll(nowInside);
            syncedEnteredCount = nowInside.size();
            syncedExpectedCount = validExpected;
            if (changed) {
                syncBlockStateAndClients();
            }

            // Feedback for players standing inside waiting on teammates
            if (animTicks % 10 == 0 && !readyPlayers.isEmpty() && readyPlayers.size() < validExpected) {
                for (ServerPlayer sp : readyPlayers) {
                    sl.sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 1.0, sp.getZ(), 4, 0.35, 0.6, 0.35, 0.02);
                    sp.displayClientMessage(
                            Component.translatable("message.simcreative.domain.waiting_in_curtain",
                                            readyPlayers.size(), validExpected)
                                    .withStyle(ChatFormatting.AQUA),
                            true);
                }
            }

            // Launch teleport ONLY when EVERY expected party member has stepped into the curtain!
            if (readyPlayers.size() >= validExpected) {
                ServerPlayer actualLeader = leaderPlayer != null ? leaderPlayer : readyPlayers.get(0);
                String targetDomain = this.domainId;
                int targetTier = this.tier;
                sl.playSound(null, worldPosition, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.9F, 1.15F);
                sl.sendParticles(ParticleTypes.FLASH,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 1.8, worldPosition.getZ() + 0.5,
                        1, 0, 0, 0, 0);
                resetToIdle();
                DomainManager.startDomain(server, actualLeader, readyPlayers, targetDomain, targetTier);
            }
        }
    }

    private void notifyPartyCurtainOpen(MinecraftServer server) {
        Component msg = expectedParty.size() > 1
                ? Component.translatable("message.simcreative.domain.curtain_open_party",
                        domainName, DomainInstance.romanTier(tier), expectedParty.size()).withStyle(ChatFormatting.GOLD)
                : Component.translatable("message.simcreative.domain.curtain_open_solo",
                        domainName, DomainInstance.romanTier(tier)).withStyle(ChatFormatting.GOLD);
        for (UUID id : expectedParty) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) sp.displayClientMessage(msg, true);
        }
    }

    private void notifyPartyTimeout(MinecraftServer server) {
        Component msg = Component.translatable("message.simcreative.domain.curtain_expired").withStyle(ChatFormatting.GRAY);
        for (UUID id : expectedParty) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) sp.displayClientMessage(msg, true);
        }
    }

    private void resetToIdle() {
        this.gateState = STATE_IDLE;
        this.animTicks = 0;
        this.stateTimeoutTicks = 0;
        this.enteredMembers.clear();
        this.syncedEnteredCount = 0;
        this.syncedExpectedCount = 0;
        syncBlockStateAndClients();
    }

    private void syncBlockStateAndClients() {
        setChanged();
        if (level != null) {
            BlockState cur = getBlockState();
            if (cur.is(ModRegistry.DOMAIN_GATE.get())
                    && cur.getValue(DomainBlocks.DomainGateBlock.OPEN) != (gateState == STATE_OPEN)) {
                level.setBlock(worldPosition, cur.setValue(DomainBlocks.DomainGateBlock.OPEN, gateState == STATE_OPEN), Block.UPDATE_ALL);
            }
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    private static String resolveBossEntityId(DomainConfig.DomainDefinition def, int tier) {
        if (def.category != DomainConfig.DomainCategory.BOSS) return "";
        DomainConfig.DifficultyDef diff = def.difficultyForTier(tier);
        if (diff == null || diff.waves == null) return "";
        for (int i = diff.waves.size() - 1; i >= 0; i--) {
            DomainConfig.WaveDef w = diff.waves.get(i);
            if (w == null || w.spawns == null) continue;
            for (DomainConfig.SpawnEntry s : w.spawns) {
                if (s != null && s.boss && s.entity != null && !s.entity.isBlank()) {
                    return s.entity;
                }
            }
        }
        return "";
    }

    private static String resolvePreviewItemId(DomainConfig.DomainDefinition def, int tier) {
        if (def.artifact_sets != null && !def.artifact_sets.isEmpty()) {
            return DomainLootGenerator.previewItemForSet(def.artifact_sets.get(0), tier);
        }
        return def.icon == null ? "simcreative:domain_key_" + tier : def.icon;
    }

    private static Item requiredTicketItem(DomainConfig.DomainDefinition def, int tier) {
        DomainConfig.DifficultyDef diff = def.difficultyForTier(tier);
        String id = (diff != null && diff.ticket_item != null && !diff.ticket_item.isBlank())
                ? diff.ticket_item : ("simcreative:domain_key_" + tier);
        ResourceLocation loc = ResourceLocation.tryParse(id);
        return loc == null ? Items.AIR : BuiltInRegistries.ITEM.get(loc);
    }

    private static boolean hasTicket(ServerPlayer player, Item item) {
        if (item == Items.AIR) return false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(item)) return true;
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("GateState", gateState);
        tag.putInt("AnimTicks", animTicks);
        tag.putString("DomainId", domainId);
        tag.putString("DomainName", domainName);
        tag.putInt("Tier", tier);
        tag.putBoolean("BossDomain", bossDomain);
        tag.putString("BossEntityId", bossEntityId);
        tag.putString("PreviewItemId", previewItemId);
        tag.putInt("EnteredCount", syncedEnteredCount);
        tag.putInt("ExpectedCount", syncedExpectedCount);
        if (leaderId != null) tag.putUUID("LeaderId", leaderId);
        ListTag partyTag = new ListTag();
        for (UUID id : expectedParty) partyTag.add(StringTag.valueOf(id.toString()));
        tag.put("ExpectedParty", partyTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        gateState = tag.getInt("GateState");
        animTicks = tag.getInt("AnimTicks");
        domainId = tag.getString("DomainId");
        domainName = tag.getString("DomainName");
        tier = Math.max(1, Math.min(5, tag.getInt("Tier")));
        bossDomain = tag.getBoolean("BossDomain");
        bossEntityId = tag.getString("BossEntityId");
        previewItemId = tag.getString("PreviewItemId");
        syncedEnteredCount = tag.getInt("EnteredCount");
        syncedExpectedCount = tag.getInt("ExpectedCount");
        leaderId = tag.hasUUID("LeaderId") ? tag.getUUID("LeaderId") : null;
        expectedParty.clear();
        ListTag partyTag = tag.getList("ExpectedParty", Tag.TAG_STRING);
        for (int i = 0; i < partyTag.size(); i++) {
            try { expectedParty.add(UUID.fromString(partyTag.getString(i))); } catch (Exception ignored) { }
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
}
