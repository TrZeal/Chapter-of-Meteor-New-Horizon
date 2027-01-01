package dev.simcreative;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.DeferredHolder;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Reusable server-side unit learning, catalyst direct activation, two-stage activation,
 * and Authority Card sealing engine driving the formed {@code cmnh:naidou_controller} (奶豆核心) multiblock:
 * <ul>
 *   <li>Left 9 (3x3) input slots accept ordinary items, Authority Cards, and blank units; units carrying
 *       recorded data are automatically relocated to the right-side unit slot or ejected.</li>
 *   <li>Center catalyst slot ({@code port_catalyst}) is strictly classified into 3 states:
 *       {@code CONFIRMED_EMPTY} (ordinary flow allowed), {@code VALID_CATALYST} (pure unmodified
 *       {@code avaritia:infinity_catalyst}, atomic 1+1 direct activation), or {@code ABNORMAL}
 *       (missing/0-slot storage, renamed/foreign-data catalyst, or dirty non-catalyst — zero consumption,
 *       never falls back to ordinary learning/RNG, preserves pause lock and warns player).</li>
 *   <li>Right 1 unit slot holds a writable Creative Resource Unit I–V or Creation Authority Unit.</li>
 *   <li>Authority Cards never participate in catalyst direct activation and always follow their independent 50% roll.</li>
 * </ul>
 */
public final class AuthorityPortEngine {
    public static final int INPUT_SLOTS = 9;
    public static final int UNIT_SLOTS = 1;
    public static final int CATALYST_SLOTS = 1;

    public static final int RESET_COOLDOWN_TICKS = 100;
    public static final int TICKS_PER_SECOND = 20;
    public static final int LEARNING_COMPLETE_PAUSE_TICKS = TICKS_PER_SECOND / 2;
    private static final long REJECT_NOTICE_COOLDOWN_TICKS = 40L;
    public static final String FAIL_CLOSED_PAUSE_SIG = "UNVERIFIED_LOCK";
    public static final String NBT_REFUND_UNVERIFIED = "Unverified";

    /** Explicit non-null sentinel handler (0 slots) representing an unavailable/missing catalyst trait. */
    public static final IItemHandlerModifiable UNAVAILABLE_HANDLER = new IItemHandlerModifiable() {
        @Override public void setStackInSlot(int slot, ItemStack stack) { }
        @Override public int getSlots() { return 0; }
        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return 0; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    };

    private static final Map<String, Long> RESET_COOLDOWN = new HashMap<>();
    private static final Map<String, Long> REJECT_NOTICE_COOLDOWN = new HashMap<>();
    private static final Set<GlobalPos> ACTIVE_TICKS = new HashSet<>();

    /**
     * Persisted refund entry.
     * <ul>
     *   <li>{@code isCorrupted()}: unparseable NBT placeholder preserved verbatim to block new batches.</li>
     *   <li>{@code isUnverified()}: uncertain-state audit-hold record ({@code "Unverified": true} in NBT)
     *       that is NEVER auto-repaid and NEVER auto-dropped on machine removal (prevents duplication).</li>
     *   <li>Otherwise: verified auto-repayable refund entry.</li>
     * </ul>
     */
    public record RefundEntry(ItemStack stack, @Nullable CompoundTag rawCorruptTag, boolean unverified) {
        public boolean isCorrupted() {
            return rawCorruptTag != null && (stack == null || stack.isEmpty());
        }

        public boolean isUnverified() {
            return unverified && !isCorrupted();
        }

        public boolean isAutoRepayable() {
            return !isCorrupted() && !unverified && stack != null && !stack.isEmpty();
        }

        public static RefundEntry ofValid(ItemStack s) {
            return new RefundEntry(s.copy(), null, false);
        }

        public static RefundEntry ofUnverified(ItemStack s) {
            return new RefundEntry(s.copy(), null, true);
        }

        public static RefundEntry ofCorrupted(CompoundTag raw) {
            return new RefundEntry(ItemStack.EMPTY, raw.copy(), false);
        }

        public RefundEntry copy() {
            if (isCorrupted()) return ofCorrupted(rawCorruptTag);
            return unverified ? ofUnverified(stack) : ofValid(stack);
        }
    }

    /** Encodes a {@link RefundEntry} to NBT, stamping {@code "Unverified": true} for audit-hold entries. */
    @Nullable
    public static CompoundTag encodeRefundEntry(HolderLookup.Provider registries, @Nullable RefundEntry entry) {
        if (entry == null) return null;
        if (entry.isCorrupted()) {
            return entry.rawCorruptTag().copy();
        }
        if (entry.stack() == null || entry.stack().isEmpty()) return null;
        Tag encoded = entry.stack().saveOptional(registries);
        if (encoded instanceof CompoundTag ct) {
            if (entry.isUnverified()) {
                ct.putBoolean(NBT_REFUND_UNVERIFIED, true);
            }
            return ct;
        }
        return null;
    }

    /** Decodes a persisted refund NBT entry while preserving corrupted entries and {@code "Unverified": true} flags. */
    public static RefundEntry decodeRefundEntry(HolderLookup.Provider registries, CompoundTag ct) {
        if (ct.contains("cmnh_corrupt_reason", Tag.TAG_STRING)) {
            return RefundEntry.ofCorrupted(ct);
        }
        boolean unverified = ct.contains(NBT_REFUND_UNVERIFIED)
                && (!ct.contains(NBT_REFUND_UNVERIFIED, Tag.TAG_BYTE) || ct.getBoolean(NBT_REFUND_UNVERIFIED));
        CompoundTag parseTag = ct;
        if (ct.contains(NBT_REFUND_UNVERIFIED)) {
            parseTag = ct.copy();
            parseTag.remove(NBT_REFUND_UNVERIFIED);
        }
        try {
            ItemStack st = ItemStack.parseOptional(registries, parseTag);
            if (!st.isEmpty()) {
                return unverified ? RefundEntry.ofUnverified(st) : RefundEntry.ofValid(st);
            }
            SimCreativeMod.LOGGER.error(
                    "Persisted Naidou refund entry parsed to empty ItemStack ({}); preserving corrupted placeholder to block new batches",
                    ct
            );
            return RefundEntry.ofCorrupted(ct);
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error(
                    "Failed to parse persisted Naidou refund entry ({}); preserving corrupted placeholder to block new batches",
                    ct, ex
            );
            return RefundEntry.ofCorrupted(ct);
        }
    }

    public record PortSummary(
            int unitCount,
            int learningItems,
            int readyItems,
            int activeItems,
            int writtenAbilities
    ) {
        public static final PortSummary EMPTY = new PortSummary(0, 0, 0, 0, 0);
    }

    public record TickResult(
            int activationPauseTicks,
            String catalystPauseSig,
            boolean catalystAbnormal,
            List<RefundEntry> pendingRefunds
    ) { }

    public record RepayOutcome(List<RefundEntry> remainingRefunds, String pauseSig) { }

    private record ExtractOutcome(
            ItemStack confirmedRefund,
            @Nullable ItemStack unverifiedAuditStack,
            boolean matchedExpected,
            boolean uncertain
    ) { }
    private record InsertOutcome(ItemStack remaining, int gained, boolean uncertain) { }
    private record RollbackOutcome(List<RefundEntry> refunds, boolean uncertain) { }

    @FunctionalInterface
    public interface StatePersister {
        void persist(int activationPauseTicks, String catalystPauseSig, List<RefundEntry> pendingRefunds);
    }

    @FunctionalInterface
    public interface CommitFeedback {
        void onCommitted(String activatedItemId, String pauseSig);
    }

    public enum CatalystSlotState {
        CONFIRMED_EMPTY,
        VALID_CATALYST,
        ABNORMAL
    }

    private record CatalystInspection(CatalystSlotState state, int validSlot) { }

    private enum ProcessResult { NONE, LEARNING, ACTIVATION, ABILITY_CARD }

    private AuthorityPortEngine() { }

    public static void clearCooldowns() {
        RESET_COOLDOWN.clear();
        REJECT_NOTICE_COOLDOWN.clear();
        ACTIVE_TICKS.clear();
    }

    public static boolean hasAnyContent(ItemStack stack) {
        return DiskData.hasData(stack);
    }

    public static boolean isWritableUnit(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof ModItems.GeneralDiskItem
                || stack.getItem() instanceof ModItems.AbilityUnitItem);
    }

    /** Strict format check for version-1 SHA-256 pause signature: {@code "v1:<64 lowercase hex>"}. */
    public static boolean isValidV1Signature(@Nullable String sig) {
        if (sig == null || sig.length() != 67 || !sig.startsWith("v1:")) return false;
        for (int i = 3; i < 67; i++) {
            char c = sig.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!hex) return false;
        }
        return true;
    }

    /** True when the pause signature represents a broken/unverified lock (distinct from normal valid v1 pause). */
    public static boolean isBrokenPauseLock(@Nullable String sig) {
        return sig != null && !sig.isEmpty() && !isValidV1Signature(sig);
    }

    /**
     * Strict 4-state reader for persisted pause signature NBT:
     * <ol>
     *   <li>Key absent -> {@code ""} (unlocked).</li>
     *   <li>Key present with wrong tag type, blank string, or non-{@code v1:<64-hex>} format ->
     *       {@link #FAIL_CLOSED_PAUSE_SIG} (fail-closed locked, never auto-unlocked).</li>
     *   <li>Key present with valid {@code v1:<64-hex>} -> returned verbatim for equality check.</li>
     * </ol>
     */
    public static String readPersistedPauseSig(@Nullable CompoundTag custom, String nbtKey) {
        if (custom == null || !custom.contains(nbtKey)) {
            return "";
        }
        if (!custom.contains(nbtKey, Tag.TAG_STRING)) {
            SimCreativeMod.LOGGER.error(
                    "Naidou pause lock NBT key '{}' has invalid tag type {}; staying fail-closed",
                    nbtKey, custom.getTagType(nbtKey)
            );
            return FAIL_CLOSED_PAUSE_SIG;
        }
        String raw = custom.getString(nbtKey);
        if (!isValidV1Signature(raw)) {
            if (!FAIL_CLOSED_PAUSE_SIG.equals(raw)) {
                SimCreativeMod.LOGGER.error(
                        "Naidou pause lock NBT key '{}' has legacy/corrupted/unknown-version value '{}'; staying fail-closed",
                        nbtKey, raw
                );
            }
            return FAIL_CLOSED_PAUSE_SIG;
        }
        return raw;
    }

    /**
     * Strict 4-state pause lock evaluator ({@code true} = stay paused, {@code false} = unlocked):
     * <ul>
     *   <li>{@code storedPauseSig} empty (key absent) -> {@code false} (unlocked).</li>
     *   <li>{@code storedPauseSig} invalid / legacy / truncated / unknown version / {@code UNVERIFIED_LOCK} ->
     *       {@code true} (ALWAYS fail-closed paused, never auto-unlocks).</li>
     *   <li>{@code currentSig} null or not valid {@code v1:<64-hex>} -> {@code true} (fail-closed paused).</li>
     *   <li>Valid {@code v1} stored == valid {@code v1} current -> {@code true} (still paused).</li>
     *   <li>Valid {@code v1} stored != valid {@code v1} current -> {@code false} (intentional edit unlocked).</li>
     * </ul>
     */
    public static boolean shouldStayPaused(@Nullable String storedPauseSig, @Nullable String currentSig) {
        if (storedPauseSig == null || storedPauseSig.isEmpty()) {
            return false;
        }
        if (!isValidV1Signature(storedPauseSig)) {
            return true;
        }
        if (!isValidV1Signature(currentSig)) {
            return true;
        }
        return storedPauseSig.equals(currentSig);
    }

    /** Inspects the dedicated catalyst slot into explicit 3-state semantics (never collapses abnormal into empty). */
    public static CatalystSlotState inspectCatalystState(@Nullable IItemHandler catalyst) {
        return inspectCatalystSlot(catalyst).state();
    }

    private static CatalystInspection inspectCatalystSlot(@Nullable IItemHandler catalyst) {
        if (catalyst == null || catalyst.getSlots() <= 0) {
            return new CatalystInspection(CatalystSlotState.ABNORMAL, -1);
        }
        int lim = Math.min(CATALYST_SLOTS, catalyst.getSlots());
        int validSlot = -1;
        for (int i = 0; i < lim; i++) {
            ItemStack st = catalyst.getStackInSlot(i);
            if (st.isEmpty()) continue;
            if (!isValidCatalystStack(st)) {
                return new CatalystInspection(CatalystSlotState.ABNORMAL, -1);
            }
            if (validSlot < 0) validSlot = i;
        }
        if (validSlot >= 0) {
            return new CatalystInspection(CatalystSlotState.VALID_CATALYST, validSlot);
        }
        return new CatalystInspection(CatalystSlotState.CONFIRMED_EMPTY, -1);
    }

    /**
     * Unified server-tick entry point for a formed Naidou controller.
     */
    public static TickResult serverTick(
            ServerLevel sl,
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable catalyst,
            IItemHandlerModifiable units,
            int activationPauseTicks,
            @Nullable String catalystPauseSig,
            @Nullable List<RefundEntry> existingPendingRefunds,
            StatePersister persister,
            Runnable onChanged
    ) {
        String safePauseSig = normalizeLoadedPauseSig(catalystPauseSig);
        List<RefundEntry> refunds = copyRefunds(existingPendingRefunds);
        if (sl == null || worldPosition == null || inputs == null || catalyst == null || units == null) {
            return new TickResult(Math.max(0, activationPauseTicks), safePauseSig, true, refunds);
        }

        GlobalPos lockKey = GlobalPos.of(sl.dimension(), worldPosition.immutable());
        if (!ACTIVE_TICKS.add(lockKey)) {
            return new TickResult(Math.max(0, activationPauseTicks), safePauseSig, false, refunds);
        }

        try {
            // 0a. Broken/unverified pause lock check FIRST: NEVER auto-repay or process anything under UNVERIFIED_LOCK
            if (isBrokenPauseLock(safePauseSig)) {
                return new TickResult(Math.max(0, activationPauseTicks), FAIL_CLOSED_PAUSE_SIG, false, refunds);
            }

            // 0b. Repay auto-repayable pending rollback refunds with Write-Ahead persistence;
            //     strictly block ALL new work until the refund queue is completely empty.
            if (!refunds.isEmpty()) {
                RepayOutcome repay = repayPendingRefunds(
                        worldPosition, inputs, catalyst, refunds, Math.max(0, activationPauseTicks), safePauseSig, persister, onChanged
                );
                refunds = repay.remainingRefunds();
                safePauseSig = repay.pauseSig();
                if (!refunds.isEmpty()) {
                    return new TickResult(Math.max(0, activationPauseTicks), safePauseSig, false, refunds);
                }
            }

            // 1. Enforce rule: units that already hold data may only reside in the right-side unit slots
            relocateOrEjectDataUnits(sl, worldPosition, inputs, units, onChanged);

            // 2. Explicit 3-state inspection of port_catalyst BEFORE unlocking or falling back
            CatalystInspection catInspect = inspectCatalystSlot(catalyst);
            if (catInspect.state() == CatalystSlotState.ABNORMAL) {
                notifyAbnormalCatalyst(sl, worldPosition);
                return new TickResult(Math.max(0, activationPauseTicks), safePauseSig, true, refunds);
            }

            // 3. Strict 4-state fail-closed pause latch check
            String activePauseSig = safePauseSig;
            if (!activePauseSig.isEmpty()) {
                String currentSig = computeDeterministicSignature(sl.registryAccess(), inputs, catalyst, units);
                if (shouldStayPaused(activePauseSig, currentSig)) {
                    return new TickResult(Math.max(0, activationPauseTicks), activePauseSig, false, refunds);
                }
                activePauseSig = "";
                persistState(persister, Math.max(0, activationPauseTicks), activePauseSig, refunds, onChanged);
            }

            if (activationPauseTicks > 0) {
                int next = activationPauseTicks - 1;
                persistState(persister, next, activePauseSig, refunds, onChanged);
                return new TickResult(next, activePauseSig, false, refunds);
            }

            // 4. Dedicated catalyst direct-activation path (ONLY when state == VALID_CATALYST)
            if (catInspect.state() == CatalystSlotState.VALID_CATALYST) {
                if (hasGeneralUnit(units)) {
                    return processCatalystDirect(
                            sl, worldPosition, inputs, catalyst, catInspect.validSlot(), units, refunds, persister, onChanged
                    );
                }
                if (hasAbilityUnit(units)) {
                    processAbilityCardsOnly(sl, worldPosition, inputs, units, onChanged);
                }
                return new TickResult(0, "", false, refunds);
            }

            // 5. CONFIRMED_EMPTY catalyst slot: 100% ordinary learning / two-stage activation / ability card flow
            int pause = 0;
            int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
            for (int i = 0; i < 64; i++) {
                boolean any = false;
                for (int slot = 0; slot < inputLim; slot++) {
                    if (!inputs.getStackInSlot(slot).isEmpty()) {
                        any = true;
                        break;
                    }
                }
                if (!any) break;

                int[] outPause = {0};
                ProcessResult result = processOne(sl, worldPosition, inputs, units, false, outPause, onChanged);
                pause = outPause[0];
                if (result == ProcessResult.NONE) break;
                if (result == ProcessResult.ACTIVATION) break;
                if (pause > 0) break;
            }
            if (pause != activationPauseTicks) {
                persistState(persister, pause, "", refunds, onChanged);
            }
            return new TickResult(pause, "", false, refunds);
        } finally {
            ACTIVE_TICKS.remove(lockKey);
        }
    }

    /**
     * Repays auto-repayable pending refund entries ONE BY ONE using Write-Ahead persistence:
     * <ol>
     *   <li>Immediately halts without touching inventory if {@code currentPauseSig} is a broken/unverified lock.</li>
     *   <li>Skips all {@code corrupted} and {@code unverified} audit-hold entries (never auto-repaid).</li>
     *   <li>Before calling {@code insertItem(..., false)}, persists the target entry downgraded to
     *       {@code unverified} along with {@link #FAIL_CLOSED_PAUSE_SIG}; if this pre-commit persist throws,
     *       aborts BEFORE calling {@code insertItem} so zero items are issued.</li>
     *   <li>Only after WAL persist succeeds does it execute {@code safeInsertBack}; post-insert commit failure
     *       leaves the WAL's {@code unverified} + {@code UNVERIFIED_LOCK} on disk so reloading NEVER replays.</li>
     * </ol>
     */
    public static RepayOutcome repayPendingRefunds(
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable catalyst,
            List<RefundEntry> pendingRefunds,
            int pauseTicks,
            @Nullable String currentPauseSig,
            @Nullable StatePersister persister,
            @Nullable Runnable onChanged
    ) {
        List<RefundEntry> working = copyRefunds(pendingRefunds);
        String nextPauseSig = normalizeLoadedPauseSig(currentPauseSig);
        if (isBrokenPauseLock(nextPauseSig)) {
            return new RepayOutcome(working, FAIL_CLOSED_PAUSE_SIG);
        }
        if (persister == null) {
            SimCreativeMod.LOGGER.error(
                    "Refusing to run refund repayment without StatePersister at {}; halting fail-closed",
                    worldPosition
            );
            return new RepayOutcome(working, FAIL_CLOSED_PAUSE_SIG);
        }

        int idx = 0;
        while (idx < working.size()) {
            RefundEntry entry = working.get(idx);
            if (entry == null) {
                working.remove(idx);
                continue;
            }
            if (entry.isCorrupted() || entry.isUnverified()) {
                // Never auto-repay corrupted or unverified audit-hold entries — keep blocking new batches
                idx++;
                continue;
            }
            ItemStack item = entry.stack();
            if (item == null || item.isEmpty()) {
                working.remove(idx);
                continue;
            }

            // Write-Ahead persistence FIRST: downgrade target entry to unverified audit-hold + UNVERIFIED_LOCK
            // BEFORE calling insertItem(..., false). If WAL persist fails, NEVER call insertItem!
            List<RefundEntry> walList = copyRefunds(working);
            walList.set(idx, RefundEntry.ofUnverified(item));
            try {
                persistState(persister, pauseTicks, FAIL_CLOSED_PAUSE_SIG, walList, onChanged);
            } catch (Throwable walEx) {
                SimCreativeMod.LOGGER.error(
                        "Write-Ahead persist failed before refund repayment at {}; aborting BEFORE insertItem and halting fail-closed",
                        worldPosition, walEx
                );
                return new RepayOutcome(working, FAIL_CLOSED_PAUSE_SIG);
            }

            IItemHandlerModifiable target = UnitTierConfig.isInfinityCatalyst(item) ? catalyst : inputs;
            InsertOutcome io = safeInsertBack(worldPosition, target, 0, item.copy());
            if (io.uncertain()) {
                if (io.remaining().isEmpty()) {
                    working.remove(idx);
                } else {
                    working.set(idx, RefundEntry.ofUnverified(io.remaining()));
                }
                nextPauseSig = FAIL_CLOSED_PAUSE_SIG;
                try {
                    persistState(persister, pauseTicks, FAIL_CLOSED_PAUSE_SIG, copyRefunds(working), onChanged);
                } catch (Throwable postEx) {
                    SimCreativeMod.LOGGER.error(
                            "Post-insert persist failed after uncertain repayment at {} (WAL already holds unverified lock)",
                            worldPosition, postEx
                    );
                }
                break;
            }

            if (io.remaining().isEmpty()) {
                working.remove(idx);
            } else {
                working.set(idx, RefundEntry.ofValid(io.remaining()));
                idx++;
            }

            try {
                persistState(persister, pauseTicks, nextPauseSig, copyRefunds(working), onChanged);
            } catch (Throwable postEx) {
                SimCreativeMod.LOGGER.error(
                        "Post-insert commit persist failed after repayment at {} (WAL already holds unverified audit-hold + UNVERIFIED_LOCK)",
                        worldPosition, postEx
                );
                return new RepayOutcome(walList, FAIL_CLOSED_PAUSE_SIG);
            }
        }
        return new RepayOutcome(working, nextPauseSig);
    }

    private static String normalizeLoadedPauseSig(@Nullable String sig) {
        if (sig == null || sig.isEmpty()) return "";
        return isValidV1Signature(sig) ? sig : FAIL_CLOSED_PAUSE_SIG;
    }

    private static void processAbilityCardsOnly(
            ServerLevel sl,
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable units,
            Runnable onChanged
    ) {
        int[] ignoredPause = {0};
        for (int i = 0; i < 64; i++) {
            ProcessResult result = processOne(sl, worldPosition, inputs, units, true, ignoredPause, onChanged);
            if (result != ProcessResult.ABILITY_CARD) break;
        }
    }

    private static TickResult processCatalystDirect(
            ServerLevel sl,
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable catalyst,
            int catSlot,
            IItemHandlerModifiable units,
            List<RefundEntry> pendingRefunds,
            StatePersister persister,
            Runnable onChanged
    ) {
        int unitSlot = findFirstGeneralUnitSlot(units);
        if (unitSlot < 0) return new TickResult(0, "", false, pendingRefunds);

        ItemStack unitSnapshot = units.getStackInSlot(unitSlot).copy();
        if (!(unitSnapshot.getItem() instanceof ModItems.GeneralDiskItem disk)) {
            return new TickResult(0, "", false, pendingRefunds);
        }
        ItemStack catSnapshot = catalyst.getStackInSlot(catSlot).copy();
        if (!isValidCatalystStack(catSnapshot)) {
            notifyAbnormalCatalyst(sl, worldPosition);
            return new TickResult(0, "", true, pendingRefunds);
        }

        List<String> existingEntries = DiskData.entries(unitSnapshot);
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        for (int inputSlot = 0; inputSlot < inputLim; inputSlot++) {
            ItemStack rawSource = inputs.getStackInSlot(inputSlot);
            if (rawSource.isEmpty()) continue;
            ItemStack sourceSnapshot = rawSource.copy();
            if (UnitTierConfig.isDedicatedNonSample(sourceSnapshot)) continue;

            ResourceLocation key = BuiltInRegistries.ITEM.getKey(sourceSnapshot.getItem());
            if (key == null) continue;
            String inputId = key.toString();

            if (existingEntries.contains(inputId)) continue;

            // First unactivated ordinary target found: validate strictly and NEVER skip ahead to later slots
            UnitTierConfig.Eligibility elig = UnitTierConfig.checkOrdinarySample(sourceSnapshot, disk.tier());
            if (elig != UnitTierConfig.Eligibility.ALLOWED) {
                notifyRejected(sl, worldPosition, sourceSnapshot, inputId, elig);
                return new TickResult(0, "", false, pendingRefunds);
            }

            if (isOnResetCooldown(sl, inputId)) {
                return new TickResult(0, "", false, pendingRefunds);
            }

            List<String> learned = DiskData.learned(unitSnapshot);
            boolean alreadyLearned = learned.contains(inputId);
            if (alreadyLearned) {
                if (existingEntries.size() >= disk.capacity()) {
                    notifyRejectedFull(sl, worldPosition, inputId);
                    return new TickResult(0, "", false, pendingRefunds);
                }
            } else if (existingEntries.size() + learned.size() >= disk.capacity()) {
                notifyRejectedFull(sl, worldPosition, inputId);
                return new TickResult(0, "", false, pendingRefunds);
            }

            ItemStack updatedUnit = unitSnapshot.copy();
            DiskData.setLearningProgress(updatedUnit, inputId, 0);
            DiskData.removeLearned(updatedUnit, inputId);
            if (!DiskData.addEntry(updatedUnit, inputId) || !DiskData.entries(updatedUnit).contains(inputId)) {
                return new TickResult(0, "", false, pendingRefunds);
            }

            return executeCatalystCommit(
                    worldPosition,
                    inputs,
                    inputSlot,
                    sourceSnapshot,
                    inputId,
                    catalyst,
                    catSlot,
                    catSnapshot,
                    units,
                    unitSlot,
                    unitSnapshot,
                    updatedUnit,
                    pendingRefunds,
                    () -> inspectCatalystSlot(catalyst).state() == CatalystSlotState.CONFIRMED_EMPTY
                            && hasUnactivatedOrdinaryInput(inputs, updatedUnit),
                    () -> computeDeterministicSignature(sl.registryAccess(), inputs, catalyst, units),
                    persister,
                    onChanged,
                    (activatedId, armedPauseSig) -> {
                        notifyNearby(sl, worldPosition, "message.simcreative.catalyst_activate_success", itemLabel(activatedId));
                        playSound(sl, worldPosition, SoundEvents.PLAYER_LEVELUP, 0.7F, 1.35F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_SUCCESS);
                        QuestProgress.activationSucceeded(sl, worldPosition);
                        if (isValidV1Signature(armedPauseSig)) {
                            notifyNearby(sl, worldPosition, "message.simcreative.catalyst_exhausted_paused");
                        }
                    }
            );
        }

        return new TickResult(0, "", false, pendingRefunds);
    }

    /**
     * Core single-settlement transactional commit for catalyst direct activation (publicly callable for
     * offline fault-injection regression tests):
     * <ul>
     *   <li>Every {@code extractItem} uses before/after slot delta read-back so a post-mutation
     *       {@code onContentsChanged} exception never swallows an extracted sample or catalyst.</li>
     *   <li>{@code rollbackPair} settles sample and catalyst independently with before/after read-back
     *       on every {@code insertItem}, so a callback crash during sample refund neither duplicates the
     *       sample nor skips refunding the catalyst.</li>
     *   <li>After confirmed disk write, persists {@link #FAIL_CLOSED_PAUSE_SIG} FIRST before evaluating
     *       {@code shouldArmExhaustionPause} / {@code pauseSignatureSupplier}, clearing the lock ONLY when
     *       no-pause is cleanly confirmed without exception.</li>
     *   <li>Post-commit feedback runs in an isolated block after settlement.</li>
     * </ul>
     */
    public static TickResult executeCatalystCommit(
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            int inputSlot,
            ItemStack sourceSnapshot,
            String inputId,
            IItemHandlerModifiable catalyst,
            int catSlot,
            ItemStack catSnapshot,
            IItemHandlerModifiable units,
            int unitSlot,
            ItemStack unitSnapshot,
            ItemStack updatedUnit,
            List<RefundEntry> pendingRefunds,
            BooleanSupplier shouldArmExhaustionPause,
            Supplier<String> pauseSignatureSupplier,
            StatePersister persister,
            Runnable onChanged,
            CommitFeedback feedback
    ) {
        // Simulate extracting exact 1 sample and 1 catalyst before mutating anything
        try {
            ItemStack simIn = inputs.extractItem(inputSlot, 1, true);
            ItemStack simCat = catalyst.extractItem(catSlot, 1, true);
            if (simIn.isEmpty() || simIn.getCount() != 1 || !ItemStack.isSameItemSameComponents(simIn, sourceSnapshot)
                    || simCat.isEmpty() || simCat.getCount() != 1 || !ItemStack.isSameItemSameComponents(simCat, catSnapshot)) {
                return new TickResult(0, "", false, copyRefunds(pendingRefunds));
            }
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error("Catalyst simulation failed at {}; aborting with zero consumption", worldPosition, ex);
            return new TickResult(0, "", false, copyRefunds(pendingRefunds));
        }

        ItemStack takenInput = ItemStack.EMPTY;
        ItemStack takenCat = ItemStack.EMPTY;
        List<RefundEntry> workingRefunds = copyRefunds(pendingRefunds);
        boolean commitConfirmed = false;
        String finalPauseSig = "";

        try {
            // Step 1: Extract 1 sample with strict delta == 1 reconciliation
            ExtractOutcome inExtract = safeExtractOne(worldPosition, inputs, inputSlot, sourceSnapshot);
            takenInput = inExtract.confirmedRefund();
            if (!inExtract.matchedExpected()) {
                ItemStack rIn = takenInput;
                takenInput = ItemStack.EMPTY;
                if (inExtract.uncertain()) {
                    finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                    if (inExtract.unverifiedAuditStack() != null && !inExtract.unverifiedAuditStack().isEmpty()) {
                        workingRefunds.add(RefundEntry.ofUnverified(inExtract.unverifiedAuditStack()));
                    }
                }
                if (!rIn.isEmpty()) {
                    RollbackOutcome rb = rollbackPair(worldPosition, inputs, catalyst, inputSlot, catSlot, rIn, ItemStack.EMPTY, workingRefunds);
                    workingRefunds = rb.refunds();
                    if (rb.uncertain()) finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                }
                if (!workingRefunds.isEmpty() || !finalPauseSig.isEmpty()) {
                    safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                }
                return new TickResult(0, finalPauseSig, false, workingRefunds);
            }

            // Step 2: Extract 1 catalyst with strict delta == 1 reconciliation
            ExtractOutcome catExtract = safeExtractOne(worldPosition, catalyst, catSlot, catSnapshot);
            takenCat = catExtract.confirmedRefund();
            if (!catExtract.matchedExpected()) {
                ItemStack rIn = takenInput;
                ItemStack rCat = takenCat;
                takenInput = ItemStack.EMPTY;
                takenCat = ItemStack.EMPTY;
                if (catExtract.uncertain()) {
                    finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                    if (catExtract.unverifiedAuditStack() != null && !catExtract.unverifiedAuditStack().isEmpty()) {
                        workingRefunds.add(RefundEntry.ofUnverified(catExtract.unverifiedAuditStack()));
                    }
                }
                RollbackOutcome rb = rollbackPair(worldPosition, inputs, catalyst, inputSlot, catSlot, rIn, rCat, workingRefunds);
                workingRefunds = rb.refunds();
                if (rb.uncertain()) finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                return new TickResult(0, finalPauseSig, false, workingRefunds);
            }

            // Step 3: Re-verify target unit slot STILL holds the exact original disk before committing
            ItemStack liveUnitBeforeWrite = units.getStackInSlot(unitSlot);
            if (liveUnitBeforeWrite.isEmpty() || !ItemStack.isSameItemSameComponents(liveUnitBeforeWrite, unitSnapshot)) {
                ItemStack rIn = takenInput;
                ItemStack rCat = takenCat;
                takenInput = ItemStack.EMPTY;
                takenCat = ItemStack.EMPTY;
                RollbackOutcome rb = rollbackPair(worldPosition, inputs, catalyst, inputSlot, catSlot, rIn, rCat, workingRefunds);
                workingRefunds = rb.refunds();
                if (rb.uncertain()) finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                return new TickResult(0, finalPauseSig, false, workingRefunds);
            }

            // Step 4: Write updated disk; capture any post-write callback exception without prematurely refunding
            Throwable writeError = null;
            try {
                units.setStackInSlot(unitSlot, updatedUnit.copy());
            } catch (Throwable ex) {
                writeError = ex;
            }

            // Step 5: Read back target slot to establish ground truth without blindly overwriting swapped disks
            ItemStack liveUnitAfterWrite = ItemStack.EMPTY;
            boolean readBackOk = false;
            try {
                liveUnitAfterWrite = units.getStackInSlot(unitSlot).copy();
                readBackOk = true;
            } catch (Throwable ex) {
                SimCreativeMod.LOGGER.error(
                        "Failed to read back unit slot after catalyst write at {}; halting conservatively",
                        worldPosition, ex
                );
            }

            if (readBackOk && ItemStack.isSameItemSameComponents(liveUnitAfterWrite, updatedUnit)
                    && DiskData.entries(liveUnitAfterWrite).contains(inputId)) {
                if (writeError != null) {
                    SimCreativeMod.LOGGER.error(
                            "Post-write notification threw after catalyst disk write already succeeded at {}; preserving commit without refund",
                            worldPosition, writeError
                    );
                }
                takenInput = ItemStack.EMPTY;
                takenCat = ItemStack.EMPTY;
                commitConfirmed = true;
            } else if (readBackOk && ItemStack.isSameItemSameComponents(liveUnitAfterWrite, unitSnapshot)) {
                if (writeError != null) {
                    SimCreativeMod.LOGGER.error(
                            "Catalyst disk write failed before mutating target disk at {}; rolling back sample and catalyst",
                            worldPosition, writeError
                    );
                }
                ItemStack rIn = takenInput;
                ItemStack rCat = takenCat;
                takenInput = ItemStack.EMPTY;
                takenCat = ItemStack.EMPTY;
                RollbackOutcome rb = rollbackPair(worldPosition, inputs, catalyst, inputSlot, catSlot, rIn, rCat, workingRefunds);
                workingRefunds = rb.refunds();
                if (rb.uncertain()) finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                return new TickResult(0, finalPauseSig, false, workingRefunds);
            } else {
                SimCreativeMod.LOGGER.error(
                        "Uncertain unit-slot state after catalyst write at {} (writeError={}); refusing to overwrite current slot and halting fail-closed",
                        worldPosition, writeError != null ? writeError.toString() : "none"
                );
                takenInput = ItemStack.EMPTY;
                takenCat = ItemStack.EMPTY;
                finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                return new TickResult(0, finalPauseSig, false, workingRefunds);
            }

            // Step 6: Fail-closed lock FIRST — immediately persist UNVERIFIED_LOCK after confirmed write,
            // then clear ONLY when shouldArmExhaustionPause cleanly returns false, or upgrade to valid v1 sig.
            finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
            safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);

            try {
                boolean needPause = shouldArmExhaustionPause.getAsBoolean();
                if (!needPause) {
                    finalPauseSig = "";
                    safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                } else {
                    String computed = pauseSignatureSupplier.get();
                    if (isValidV1Signature(computed)) {
                        finalPauseSig = computed;
                        safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
                    }
                }
            } catch (Throwable pauseEx) {
                SimCreativeMod.LOGGER.error(
                        "Failed to evaluate/compute exhaustion pause after confirmed catalyst write at {}; retaining persisted FAIL_CLOSED_PAUSE_SIG",
                        worldPosition, pauseEx
                );
                finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
            }
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error("Catalyst direct activation transaction error at {}", worldPosition, ex);
            if (!commitConfirmed && (!takenInput.isEmpty() || !takenCat.isEmpty())) {
                ItemStack rIn = takenInput;
                ItemStack rCat = takenCat;
                takenInput = ItemStack.EMPTY;
                takenCat = ItemStack.EMPTY;
                RollbackOutcome rb = rollbackPair(worldPosition, inputs, catalyst, inputSlot, catSlot, rIn, rCat, workingRefunds);
                workingRefunds = rb.refunds();
                if (rb.uncertain()) finalPauseSig = FAIL_CLOSED_PAUSE_SIG;
                safePersist(worldPosition, persister, 0, finalPauseSig, workingRefunds, onChanged);
            }
            return new TickResult(0, finalPauseSig, false, workingRefunds);
        }

        // Step 7: Strictly isolated post-commit feedback — exceptions NEVER undo inventory or disk state
        if (commitConfirmed && feedback != null) {
            try {
                feedback.onCommitted(inputId, finalPauseSig);
            } catch (Throwable fbEx) {
                SimCreativeMod.LOGGER.error("Post-commit catalyst feedback failed at {} (commit preserved)", worldPosition, fbEx);
            }
        }
        return new TickResult(0, finalPauseSig, false, workingRefunds);
    }

    /**
     * Extracts 1 item from {@code handler[slot]} with strict {@code beforeCount - afterCount == 1}
     * read-back verification. If {@code extractItem} throws and the slot lost more than 1 item
     * (e.g., a callback moved the remaining stack to another slot), changed item type, or failed
     * read-back, we NEVER auto-refund the whole slot delta — instead we record an unverified
     * audit-hold entry (capped at 1 item) and halt fail-closed with {@link #FAIL_CLOSED_PAUSE_SIG}.
     */
    private static ExtractOutcome safeExtractOne(
            BlockPos worldPosition,
            IItemHandlerModifiable handler,
            int slot,
            ItemStack expectedSnapshot
    ) {
        ItemStack before;
        try {
            before = handler.getStackInSlot(slot).copy();
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error("Failed to read slot {} before extract at {}", slot, worldPosition, ex);
            return new ExtractOutcome(ItemStack.EMPTY, null, false, true);
        }
        if (before.isEmpty() || !ItemStack.isSameItemSameComponents(before, expectedSnapshot)) {
            return new ExtractOutcome(ItemStack.EMPTY, null, false, false);
        }

        try {
            ItemStack taken = handler.extractItem(slot, 1, false);
            boolean matched = !taken.isEmpty() && taken.getCount() == 1
                    && ItemStack.isSameItemSameComponents(taken, expectedSnapshot);
            if (matched) {
                return new ExtractOutcome(taken.copy(), null, true, false);
            }
            if (taken.isEmpty()) {
                return new ExtractOutcome(ItemStack.EMPTY, null, false, false);
            }
            if (taken.getCount() == 1) {
                return new ExtractOutcome(taken.copy(), null, false, false);
            }
            SimCreativeMod.LOGGER.error(
                    "extractItem(slot={}, amount=1) returned unexpected count {} at {}; halting fail-closed with 1-item audit record",
                    slot, taken.getCount(), worldPosition
            );
            return new ExtractOutcome(ItemStack.EMPTY, before.copyWithCount(1), false, true);
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error(
                    "extractItem threw on slot {} at {}; reconciling strict delta == 1 before rollback",
                    slot, worldPosition, ex
            );
            try {
                ItemStack after = handler.getStackInSlot(slot).copy();
                if (after.isEmpty()) {
                    if (before.getCount() == 1) {
                        return new ExtractOutcome(before.copyWithCount(1), null, false, false);
                    }
                    SimCreativeMod.LOGGER.error(
                            "Slot {} at {} became empty from count {} after 1-item extractItem exception (possible callback relocation); refusing multi-item refund and halting fail-closed",
                            slot, worldPosition, before.getCount()
                    );
                    return new ExtractOutcome(ItemStack.EMPTY, before.copyWithCount(1), false, true);
                }
                if (ItemStack.isSameItemSameComponents(after, before)) {
                    int delta = before.getCount() - after.getCount();
                    if (delta == 1) {
                        return new ExtractOutcome(before.copyWithCount(1), null, false, false);
                    }
                    if (delta == 0) {
                        return new ExtractOutcome(ItemStack.EMPTY, null, false, false);
                    }
                    SimCreativeMod.LOGGER.error(
                            "Slot {} at {} had unexpected delta {} on 1-item extractItem exception; refusing auto-refund and halting fail-closed",
                            slot, worldPosition, delta
                    );
                    return new ExtractOutcome(ItemStack.EMPTY, before.copyWithCount(1), false, true);
                }
                SimCreativeMod.LOGGER.error(
                        "Slot {} at {} changed unexpectedly after extractItem exception (before={}, after={}); halting fail-closed",
                        slot, worldPosition, before, after
                );
                return new ExtractOutcome(ItemStack.EMPTY, before.copyWithCount(1), false, true);
            } catch (Throwable readEx) {
                SimCreativeMod.LOGGER.error(
                        "Failed to read back slot {} after extractItem exception at {}; halting fail-closed",
                        slot, worldPosition, readEx
                );
                return new ExtractOutcome(ItemStack.EMPTY, before.copyWithCount(1), false, true);
            }
        }
    }

    /**
     * Inserts {@code stack} back into {@code handler} with strict single-slot read-back verification.
     * If {@code insertItem} throws on a slot and read-back cannot prove the entire {@code rem} landed
     * (including read-back failure or unexpected contents), this method sets {@code uncertain = true}
     * and IMMEDIATELY {@code break}s out of the loop so remaining slots are NEVER retried with a
     * potentially already-landed item.
     */
    private static InsertOutcome safeInsertBack(
            BlockPos worldPosition,
            IItemHandlerModifiable handler,
            int preferredSlot,
            ItemStack stack
    ) {
        if (stack == null || stack.isEmpty()) {
            return new InsertOutcome(ItemStack.EMPTY, 0, false);
        }
        ItemStack rem = stack.copy();
        int totalGained = 0;
        boolean uncertain = false;
        int slots;
        try {
            slots = handler.getSlots();
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error("Failed to query slot count during insertBack at {}", worldPosition, ex);
            return new InsertOutcome(rem, 0, true);
        }

        List<Integer> order = new ArrayList<>(slots);
        if (preferredSlot >= 0 && preferredSlot < slots) order.add(preferredSlot);
        for (int s = 0; s < slots; s++) {
            if (s != preferredSlot) order.add(s);
        }

        for (int s : order) {
            if (rem.isEmpty()) break;
            ItemStack before;
            try {
                before = handler.getStackInSlot(s).copy();
            } catch (Throwable readEx) {
                SimCreativeMod.LOGGER.error(
                        "Failed to read slot {} before insertBack at {}; aborting remaining slots fail-closed",
                        s, worldPosition, readEx
                );
                uncertain = true;
                break;
            }

            try {
                ItemStack afterRem = handler.insertItem(s, rem.copy(), false);
                int left = afterRem.isEmpty() ? 0 : afterRem.getCount();
                int gained = Math.max(0, rem.getCount() - left);
                totalGained += gained;
                rem = left > 0 ? afterRem.copy() : ItemStack.EMPTY;
            } catch (Throwable ex) {
                SimCreativeMod.LOGGER.error(
                        "insertItem threw on slot {} during refund/repay at {}; reconciling real landed delta",
                        s, worldPosition, ex
                );
                try {
                    ItemStack after = handler.getStackInSlot(s).copy();
                    int gained = 0;
                    if (before.isEmpty()) {
                        if (after.isEmpty()) {
                            gained = 0;
                        } else if (ItemStack.isSameItemSameComponents(after, rem)) {
                            gained = Math.min(rem.getCount(), after.getCount());
                        } else {
                            uncertain = true;
                        }
                    } else if (ItemStack.isSameItemSameComponents(before, rem)
                            && !after.isEmpty() && ItemStack.isSameItemSameComponents(after, before)) {
                        int diff = after.getCount() - before.getCount();
                        if (diff >= 0) {
                            gained = Math.min(rem.getCount(), diff);
                        } else {
                            uncertain = true;
                        }
                    } else if (ItemStack.isSameItemSameComponents(after, before) && after.getCount() == before.getCount()) {
                        gained = 0;
                    } else {
                        uncertain = true;
                    }

                    if (gained > 0) {
                        totalGained += gained;
                        int left = rem.getCount() - gained;
                        rem = left > 0 ? rem.copyWithCount(left) : ItemStack.EMPTY;
                    }
                    // If an insertItem exception left any unaccounted remainder, halt immediately rather
                    // than retrying later slots with an item that a callback may have already relocated.
                    if (!rem.isEmpty()) {
                        uncertain = true;
                    }
                } catch (Throwable readEx) {
                    SimCreativeMod.LOGGER.error(
                            "Failed to read back slot {} after insertItem exception at {}; stopping cross-slot retry fail-closed",
                            s, worldPosition, readEx
                    );
                    uncertain = true;
                }
                if (uncertain) {
                    break;
                }
            }
        }
        return new InsertOutcome(rem, totalGained, uncertain);
    }

    /**
     * Rolls back sample and catalyst in TWO STRICTLY INDEPENDENT blocks so a callback exception while
     * refunding the sample NEVER prevents refunding the catalyst and NEVER duplicates already-landed items.
     * Any uncertain remainder is queued as {@link RefundEntry#ofUnverified(ItemStack)} so it is never
     * auto-repaid or auto-dropped on break.
     */
    private static RollbackOutcome rollbackPair(
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable catalyst,
            int preferredInputSlot,
            int preferredCatSlot,
            ItemStack takenInput,
            ItemStack takenCat,
            List<RefundEntry> existingRefunds
    ) {
        List<RefundEntry> out = copyRefunds(existingRefunds);
        boolean uncertain = false;

        if (takenInput != null && !takenInput.isEmpty()) {
            try {
                InsertOutcome io = safeInsertBack(worldPosition, inputs, preferredInputSlot, takenInput.copy());
                if (!io.remaining().isEmpty()) {
                    out.add(io.uncertain()
                            ? RefundEntry.ofUnverified(io.remaining())
                            : RefundEntry.ofValid(io.remaining()));
                }
                if (io.uncertain()) uncertain = true;
            } catch (Throwable ex) {
                SimCreativeMod.LOGGER.error("Unexpected error during sample rollback at {}; queueing unverified sample audit record", worldPosition, ex);
                out.add(RefundEntry.ofUnverified(takenInput.copy()));
                uncertain = true;
            }
        }

        if (takenCat != null && !takenCat.isEmpty()) {
            try {
                InsertOutcome io = safeInsertBack(worldPosition, catalyst, preferredCatSlot, takenCat.copy());
                if (!io.remaining().isEmpty()) {
                    out.add(io.uncertain()
                            ? RefundEntry.ofUnverified(io.remaining())
                            : RefundEntry.ofValid(io.remaining()));
                }
                if (io.uncertain()) uncertain = true;
            } catch (Throwable ex) {
                SimCreativeMod.LOGGER.error("Unexpected error during catalyst rollback at {}; queueing unverified catalyst audit record", worldPosition, ex);
                out.add(RefundEntry.ofUnverified(takenCat.copy()));
                uncertain = true;
            }
        }

        return new RollbackOutcome(out, uncertain);
    }

    private static void safePersist(
            BlockPos worldPosition,
            @Nullable StatePersister persister,
            int pauseTicks,
            String pauseSig,
            List<RefundEntry> pendingRefunds,
            @Nullable Runnable onChanged
    ) {
        try {
            persistState(persister, pauseTicks, pauseSig, pendingRefunds, onChanged);
        } catch (Throwable persistEx) {
            SimCreativeMod.LOGGER.error("Failed to persist Naidou state at {}", worldPosition, persistEx);
        }
    }

    private static void persistState(
            @Nullable StatePersister persister,
            int pauseTicks,
            String pauseSig,
            List<RefundEntry> pendingRefunds,
            @Nullable Runnable onChanged
    ) {
        if (persister != null) {
            persister.persist(pauseTicks, pauseSig, pendingRefunds);
        }
        if (onChanged != null) {
            onChanged.run();
        }
    }

    private static boolean hasUnactivatedOrdinaryInput(IItemHandler inputs, ItemStack unit) {
        List<String> activeEntries = DiskData.entries(unit);
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        for (int i = 0; i < inputLim; i++) {
            ItemStack stack = inputs.getStackInSlot(i);
            if (stack.isEmpty() || UnitTierConfig.isDedicatedNonSample(stack)) continue;
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (key == null) continue;
            if (!activeEntries.contains(key.toString())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isValidCatalystStack(@Nullable ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && UnitTierConfig.isInfinityCatalyst(stack)
                && !UnitTierConfig.hasForeignData(stack);
    }

    private static boolean hasGeneralUnit(IItemHandler units) {
        return findFirstGeneralUnitSlot(units) >= 0;
    }

    private static int findFirstGeneralUnitSlot(IItemHandler units) {
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            if (units.getStackInSlot(slot).getItem() instanceof ModItems.GeneralDiskItem) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean hasAbilityUnit(IItemHandler units) {
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            if (units.getStackInSlot(slot).getItem() instanceof ModItems.AbilityUnitItem) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOnResetCooldown(ServerLevel sl, String inputId) {
        Long until = RESET_COOLDOWN.get(inputId);
        if (until == null) return false;
        if (sl.getGameTime() < until) return true;
        RESET_COOLDOWN.remove(inputId);
        return false;
    }

    /**
     * Computes a cross-restart deterministic SHA-256 container signature using Minecraft's native
     * {@link ItemStack#saveOptional(HolderLookup.Provider)} NBT serialization with recursively sorted
     * CompoundTag keys (no arbitrary Java object stringification). Returns {@code null} on any encoding
     * error so callers fail closed and keep the pause lock active.
     */
    @Nullable
    public static String computeDeterministicSignature(
            HolderLookup.Provider registries,
            IItemHandler inputs,
            IItemHandler catalyst,
            IItemHandler units
    ) {
        try {
            StringBuilder canonical = new StringBuilder(256);
            canonical.append("IN[");
            appendCanonicalHandlerNbt(canonical, registries, inputs, INPUT_SLOTS);
            canonical.append("]|CAT[");
            appendCanonicalHandlerNbt(canonical, registries, catalyst, CATALYST_SLOTS);
            canonical.append("]|UNIT[");
            appendCanonicalHandlerNbt(canonical, registries, units, UNIT_SLOTS);
            canonical.append(']');

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2 + 3);
            hex.append("v1:");
            for (byte b : hash) {
                hex.append(Character.forDigit((b >>> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Throwable ex) {
            SimCreativeMod.LOGGER.error("Failed to compute deterministic NBT signature for Naidou pause lock; staying fail-closed", ex);
            return null;
        }
    }

    private static void appendCanonicalHandlerNbt(
            StringBuilder out,
            HolderLookup.Provider registries,
            IItemHandler handler,
            int maxSlots
    ) {
        int lim = Math.min(maxSlots, handler.getSlots());
        out.append("n=").append(lim).append(';');
        for (int i = 0; i < lim; i++) {
            out.append(i).append('=');
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Tag encoded = stack.saveOptional(registries);
                appendCanonicalTag(out, encoded);
            } else {
                out.append("EMPTY");
            }
            out.append(';');
        }
    }

    private static void appendCanonicalTag(StringBuilder out, Tag tag) {
        if (tag instanceof CompoundTag compound) {
            out.append('{');
            List<String> keys = new ArrayList<>(compound.getAllKeys());
            Collections.sort(keys);
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) out.append(',');
                String k = keys.get(i);
                appendEscapedString(out, k);
                out.append(':');
                Tag child = compound.get(k);
                if (child != null) appendCanonicalTag(out, child);
            }
            out.append('}');
        } else if (tag instanceof ListTag list) {
            out.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) out.append(',');
                appendCanonicalTag(out, list.get(i));
            }
            out.append(']');
        } else if (tag instanceof StringTag str) {
            appendEscapedString(out, str.getAsString());
        } else if (tag instanceof ByteArrayTag ba) {
            out.append("B[");
            byte[] arr = ba.getAsByteArray();
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) out.append(',');
                out.append(arr[i]);
            }
            out.append(']');
        } else if (tag instanceof IntArrayTag ia) {
            out.append("I[");
            int[] arr = ia.getAsIntArray();
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) out.append(',');
                out.append(arr[i]);
            }
            out.append(']');
        } else if (tag instanceof LongArrayTag la) {
            out.append("L[");
            long[] arr = la.getAsLongArray();
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) out.append(',');
                out.append(arr[i]);
            }
            out.append(']');
        } else if (tag instanceof NumericTag num) {
            out.append('T').append(tag.getId()).append(':').append(num.getAsString());
        } else {
            out.append('T').append(tag.getId()).append(':').append(tag.getAsString());
        }
    }

    private static void appendEscapedString(StringBuilder out, String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' || c == '"') {
                out.append('\\').append(c);
            } else {
                out.append(c);
            }
        }
        out.append('"');
    }

    private static List<RefundEntry> copyRefunds(@Nullable List<RefundEntry> src) {
        if (src == null || src.isEmpty()) return new ArrayList<>();
        List<RefundEntry> out = new ArrayList<>(src.size());
        for (RefundEntry r : src) {
            if (r != null) out.add(r.copy());
        }
        return out;
    }

    private static void relocateOrEjectDataUnits(
            ServerLevel sl,
            BlockPos pos,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable units,
            Runnable onChanged
    ) {
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        int unitLim = Math.min(UNIT_SLOTS, units.getSlots());
        boolean changed = false;
        for (int i = 0; i < inputLim; i++) {
            ItemStack stack = inputs.getStackInSlot(i);
            if (stack.isEmpty() || !hasAnyContent(stack)) continue;

            ItemStack taken = stack.copy();
            inputs.setStackInSlot(i, ItemStack.EMPTY);
            changed = true;

            boolean placed = false;
            if (isWritableUnit(taken) && taken.getCount() == 1) {
                for (int u = 0; u < unitLim; u++) {
                    if (units.getStackInSlot(u).isEmpty()) {
                        units.setStackInSlot(u, taken);
                        placed = true;
                        break;
                    }
                }
            }
            if (!placed) {
                Block.popResource(sl, pos, taken);
            }
        }
        if (changed && onChanged != null) {
            onChanged.run();
        }
    }

    private static ProcessResult processOne(
            ServerLevel sl,
            BlockPos worldPosition,
            IItemHandlerModifiable inputs,
            IItemHandlerModifiable units,
            boolean abilityCardsOnly,
            int[] outPause,
            Runnable onChanged
    ) {
        int inputLim = Math.min(INPUT_SLOTS, inputs.getSlots());
        for (int input = 0; input < inputLim; input++) {
            ItemStack source = inputs.getStackInSlot(input);
            if (source.isEmpty()) continue;
            if (source.getItem() instanceof ModItems.GeneralDiskItem
                    || source.getItem() instanceof ModItems.AbilityUnitItem
                    || source.getItem() instanceof ModItems.CreativeUnitItem
                    || source.getItem() instanceof ModItems.BindingCardItem) {
                continue;
            }

            boolean abilityCard = source.getItem() instanceof ModItems.ModuleItem;
            if (abilityCardsOnly && !abilityCard) continue;

            String inputId = BuiltInRegistries.ITEM.getKey(source.getItem()).toString();
            if (!abilityCard && isOnResetCooldown(sl, inputId)) {
                continue;
            }

            int target;
            if (abilityCard) {
                ModItems.ModuleItem module = (ModItems.ModuleItem) source.getItem();
                if (!DiskData.ABILITY_IDS.contains(module.ability())) continue;
                target = findEmptyAbilityUnit(units);
            } else {
                target = findGeneralUnit(sl, worldPosition, units, source, inputId);
            }
            if (target < 0) continue;

            ItemStack unit = units.getStackInSlot(target).copy();
            ProcessResult result = ProcessResult.LEARNING;
            if (abilityCard) {
                if (sl.random.nextFloat() < GameplayConfig.abilityCardSuccessChance()) {
                    ModItems.ModuleItem module = (ModItems.ModuleItem) source.getItem();
                    DiskData.setEntries(unit, List.of(module.ability()));
                    notifyNearby(sl, worldPosition, "message.simcreative.ability_success", source.getHoverName());
                    playSound(sl, worldPosition, SoundEvents.PLAYER_LEVELUP, 0.5F, 1.4F);
                    awardNearby(sl, worldPosition, ModStats.ABILITY_WRITTEN);
                    QuestProgress.abilityWritten(sl, worldPosition);
                } else {
                    notifyNearby(sl, worldPosition, "message.simcreative.ability_failed", source.getHoverName());
                    playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.6F, 1.0F);
                    awardNearby(sl, worldPosition, ModStats.ABILITY_FAILED);
                }
                result = ProcessResult.ABILITY_CARD;
            } else if (DiskData.learned(unit).contains(inputId)) {
                PityData pity = PityData.get(sl);
                int previousAttempts = pity.attempts(inputId);
                double triggerChance = GameplayConfig.activationTriggerChance(previousAttempts);
                if (sl.random.nextDouble() >= triggerChance) {
                    int nextAttempts = previousAttempts + 1;
                    pity.setAttempts(inputId, nextAttempts);
                    double nextChance = GameplayConfig.activationTriggerChance(nextAttempts);
                    notifyNearby(sl, worldPosition, "message.simcreative.activation_not_triggered", itemLabel(inputId),
                            percent(triggerChance), percent(nextChance));
                    playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.35F, 1.35F);
                    awardNearby(sl, worldPosition, ModStats.ACTIVATION_FAILED);
                } else {
                    pity.setAttempts(inputId, 0);
                    double roll = sl.random.nextDouble();
                    double success = GameplayConfig.activationSuccessChance();
                    double reset = GameplayConfig.activationResetChance();
                    if (roll < success) {
                        DiskData.removeLearned(unit, inputId);
                        DiskData.addEntry(unit, inputId);
                        notifyNearby(sl, worldPosition, "message.simcreative.activate_success", itemLabel(inputId));
                        playSound(sl, worldPosition, SoundEvents.PLAYER_LEVELUP, 0.7F, 1.2F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_SUCCESS);
                        QuestProgress.activationSucceeded(sl, worldPosition);
                    } else if (roll < success + reset) {
                        DiskData.removeLearned(unit, inputId);
                        DiskData.setLearningProgress(unit, inputId, 0);
                        RESET_COOLDOWN.put(inputId, sl.getGameTime() + RESET_COOLDOWN_TICKS);
                        notifyNearby(sl, worldPosition, "message.simcreative.activate_reset", itemLabel(inputId));
                        playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.8F, 0.8F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_RESET);
                        QuestProgress.activationReset(sl, worldPosition);
                    } else {
                        notifyNearby(sl, worldPosition, "message.simcreative.activate_failed", itemLabel(inputId));
                        playSound(sl, worldPosition, SoundEvents.VILLAGER_NO, 0.5F, 1.1F);
                        awardNearby(sl, worldPosition, ModStats.ACTIVATION_FAILED);
                    }
                }
                result = ProcessResult.ACTIVATION;
            } else {
                int progress = DiskData.learningProgress(unit, inputId) + 1;
                int required = GameplayConfig.learningRequired();
                if (progress >= required) {
                    DiskData.setLearningProgress(unit, inputId, 0);
                    DiskData.addLearned(unit, inputId);
                    outPause[0] = LEARNING_COMPLETE_PAUSE_TICKS;
                    notifyNearby(sl, worldPosition, "message.simcreative.learned", itemLabel(inputId), required, required);
                    playSound(sl, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.2F);
                    awardNearby(sl, worldPosition, ModStats.LEARNED);
                } else {
                    DiskData.setLearningProgress(unit, inputId, progress);
                    notifyNearby(sl, worldPosition, "message.simcreative.learn_progress", itemLabel(inputId), progress, required);
                    playSound(sl, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.15F, 0.8F + 0.4F * progress / required);
                }
            }

            units.setStackInSlot(target, unit);
            ItemStack nextSource = source.copy();
            nextSource.shrink(1);
            inputs.setStackInSlot(input, nextSource.isEmpty() ? ItemStack.EMPTY : nextSource);
            if (onChanged != null) onChanged.run();
            return result;
        }
        return ProcessResult.NONE;
    }

    private static int findEmptyAbilityUnit(IItemHandler units) {
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (unit.getItem() instanceof ModItems.AbilityUnitItem && DiskData.entries(unit).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    private static int findGeneralUnit(
            ServerLevel sl,
            BlockPos pos,
            IItemHandler units,
            ItemStack source,
            String itemId
    ) {
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        UnitTierConfig.Eligibility firstRejection = null;

        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (!(unit.getItem() instanceof ModItems.GeneralDiskItem type)) continue;
            List<String> entries = DiskData.entries(unit);
            if (entries.contains(itemId)) continue;
            if (!DiskData.learned(unit).contains(itemId)) continue;

            UnitTierConfig.Eligibility elig = UnitTierConfig.checkOrdinarySample(source, type.tier());
            if (elig != UnitTierConfig.Eligibility.ALLOWED) {
                if (firstRejection == null) firstRejection = elig;
                continue;
            }
            if (entries.size() >= type.capacity()) continue;
            return slot;
        }

        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (!(unit.getItem() instanceof ModItems.GeneralDiskItem type)) continue;
            List<String> entries = DiskData.entries(unit);
            if (entries.contains(itemId)) continue;
            List<String> learned = DiskData.learned(unit);
            if (learned.contains(itemId)) continue;

            UnitTierConfig.Eligibility elig = UnitTierConfig.checkOrdinarySample(source, type.tier());
            if (elig != UnitTierConfig.Eligibility.ALLOWED) {
                if (firstRejection == null) firstRejection = elig;
                continue;
            }
            if (entries.size() + learned.size() >= type.capacity()) continue;
            return slot;
        }

        if (firstRejection != null) {
            notifyRejected(sl, pos, source, itemId, firstRejection);
        }
        return -1;
    }

    private static void notifyAbnormalCatalyst(ServerLevel sl, BlockPos pos) {
        String throttleKey = sl.dimension().location() + "|" + pos.asLong() + "|CAT_ABNORMAL";
        long now = sl.getGameTime();
        Long until = REJECT_NOTICE_COOLDOWN.get(throttleKey);
        if (until != null && now < until) return;
        if (REJECT_NOTICE_COOLDOWN.size() > 512) REJECT_NOTICE_COOLDOWN.clear();
        REJECT_NOTICE_COOLDOWN.put(throttleKey, now + REJECT_NOTICE_COOLDOWN_TICKS);
        notifyNearby(sl, pos, "message.simcreative.catalyst_slot_abnormal");
    }

    private static void notifyRejected(
            ServerLevel sl,
            BlockPos pos,
            ItemStack source,
            String itemId,
            UnitTierConfig.Eligibility reason
    ) {
        String throttleKey = sl.dimension().location() + "|" + pos.asLong() + "|" + itemId + "|" + reason.name();
        long now = sl.getGameTime();
        Long until = REJECT_NOTICE_COOLDOWN.get(throttleKey);
        if (until != null && now < until) return;
        if (REJECT_NOTICE_COOLDOWN.size() > 512) REJECT_NOTICE_COOLDOWN.clear();
        REJECT_NOTICE_COOLDOWN.put(throttleKey, now + REJECT_NOTICE_COOLDOWN_TICKS);

        switch (reason) {
            case CONFIG_INVALID -> notifyNearby(sl, pos, "message.simcreative.policy_invalid");
            case BANNED -> notifyNearby(sl, pos, "message.simcreative.item_banned", source.getHoverName());
            case FOREIGN_DATA -> notifyNearby(sl, pos, "message.simcreative.foreign_data_rejected", source.getHoverName());
            case TIER_TOO_LOW -> notifyNearby(sl, pos, "message.simcreative.tier_too_low",
                    source.getHoverName(), UnitTierConfig.tierRoman(UnitTierConfig.minTier(source)));
            default -> { }
        }
    }

    private static void notifyRejectedFull(ServerLevel sl, BlockPos pos, String itemId) {
        String throttleKey = sl.dimension().location() + "|" + pos.asLong() + "|" + itemId + "|FULL";
        long now = sl.getGameTime();
        Long until = REJECT_NOTICE_COOLDOWN.get(throttleKey);
        if (until != null && now < until) return;
        if (REJECT_NOTICE_COOLDOWN.size() > 512) REJECT_NOTICE_COOLDOWN.clear();
        REJECT_NOTICE_COOLDOWN.put(throttleKey, now + REJECT_NOTICE_COOLDOWN_TICKS);
        notifyNearby(sl, pos, "message.simcreative.unit_full", itemLabel(itemId));
    }

    /** Sends a chat summary of all learning, pending, and active items stored in the right-side units. */
    public static void sendLearningSummary(ServerPlayer player, IItemHandler units) {
        if (player == null) return;
        player.displayClientMessage(Component.translatable("gui.simcreative.learning_summary.header"), false);
        boolean any = false;
        int required = GameplayConfig.learningRequired();
        if (units != null) {
            int lim = Math.min(UNIT_SLOTS, units.getSlots());
            for (int slot = 0; slot < lim; slot++) {
                ItemStack unit = units.getStackInSlot(slot);
                if (unit.isEmpty()) continue;
                for (Map.Entry<String, Integer> entry : DiskData.learning(unit).entrySet()) {
                    player.displayClientMessage(Component.translatable(
                            "gui.simcreative.learning_summary.pending",
                            itemLabel(entry.getKey()), entry.getValue(), required), false);
                    any = true;
                }
                for (String id : DiskData.learned(unit)) {
                    player.displayClientMessage(Component.translatable(
                            "gui.simcreative.learning_summary.ready", itemLabel(id), required, required), false);
                    any = true;
                }
                if (unit.getItem() instanceof ModItems.GeneralDiskItem type) {
                    for (String id : DiskData.entries(unit)) {
                        ItemStack bare = AuthorityService.stackForId(id);
                        UnitTierConfig.Eligibility elig = UnitTierConfig.checkOrdinaryEntry(bare, type.tier());
                        if (elig == UnitTierConfig.Eligibility.TIER_TOO_LOW) {
                            player.displayClientMessage(Component.translatable(
                                    "gui.simcreative.learning_summary.active_tier_low",
                                    itemLabel(id), UnitTierConfig.tierRoman(UnitTierConfig.minTier(bare))), false);
                        } else if (elig == UnitTierConfig.Eligibility.BANNED) {
                            player.displayClientMessage(Component.translatable(
                                    "gui.simcreative.learning_summary.active_banned", itemLabel(id)), false);
                        } else if (elig == UnitTierConfig.Eligibility.CONFIG_INVALID) {
                            player.displayClientMessage(Component.translatable(
                                    "gui.simcreative.learning_summary.active_policy_invalid", itemLabel(id)), false);
                        } else {
                            player.displayClientMessage(Component.translatable(
                                    "gui.simcreative.learning_summary.active", itemLabel(id)), false);
                        }
                        any = true;
                    }
                } else if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                    for (String ability : DiskData.entries(unit)) {
                        player.displayClientMessage(Component.translatable(
                                "gui.simcreative.learning_summary.active",
                                Component.translatable("ability.simcreative." + ability)), false);
                        any = true;
                    }
                }
            }
        }
        if (!any) {
            player.displayClientMessage(Component.translatable("gui.simcreative.learning_summary.empty"), false);
        }
    }

    /** Aggregates unit & entry counts for live CRT UI and Jade display. */
    public static PortSummary summarizeUnits(IItemHandler units) {
        if (units == null) return PortSummary.EMPTY;
        int unitCount = 0;
        int learningItems = 0;
        int readyItems = 0;
        int activeItems = 0;
        int writtenAbilities = 0;
        int lim = Math.min(UNIT_SLOTS, units.getSlots());
        for (int slot = 0; slot < lim; slot++) {
            ItemStack unit = units.getStackInSlot(slot);
            if (unit.isEmpty()) continue;
            unitCount++;
            learningItems += DiskData.learning(unit).size();
            readyItems += DiskData.learned(unit).size();
            if (unit.getItem() instanceof ModItems.GeneralDiskItem) {
                activeItems += DiskData.entries(unit).size();
            } else if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                writtenAbilities += DiskData.entries(unit).size();
            }
        }
        return new PortSummary(unitCount, learningItems, readyItems, activeItems, writtenAbilities);
    }

    private static Component itemLabel(String id) {
        ItemStack stack = AuthorityService.stackForId(id);
        return stack.isEmpty() ? Component.literal(id) : stack.getHoverName();
    }

    private static String percent(double chance) {
        return String.format(Locale.ROOT, "%.2f%%", chance * 100.0);
    }

    private static void notifyNearby(ServerLevel level, BlockPos pos, String key, Object... args) {
        Component message = Component.translatable(key, args);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= 32.0 * 32.0) player.displayClientMessage(message, true);
        }
    }

    private static void awardNearby(
            ServerLevel level,
            BlockPos pos,
            DeferredHolder<ResourceLocation, ResourceLocation> stat
    ) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= 32.0 * 32.0) ModStats.award(player, stat);
        }
    }

    private static void playSound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
    }
}
