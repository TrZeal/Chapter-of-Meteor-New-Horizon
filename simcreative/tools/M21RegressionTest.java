import dev.simcreative.AuthorityPortEngine;
import dev.simcreative.DiskData;
import dev.simcreative.ModNetwork;
import dev.simcreative.UnitTierConfig;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Offline JVM regression test harness directly executing CMNHcore 0.14.4 classes for:
 *  1) P1-1 UnitTierConfig strict fail-closed validation & previous-snapshot retention
 *  2) P1-3 AuthorityPortEngine fault-injection & 4 item-conservation counterexamples
 *  3) P1-4 readPersistedPauseSig & shouldStayPaused 5 strict fail-closed cases
 *  4) P2-A Cross-session client tooltip isolation
 */
public final class M21RegressionTest {
    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAIL: " + msg);
        }
        passed++;
        System.out.println("  OK: " + msg);
    }

    public static void main(String[] args) throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        Path repoConfig = args.length > 0
                ? Path.of(args[0])
                : Path.of("..", "config", "simulated_creative", "unit_tiers.json");

        System.out.println("=== Suite 1: P1-1 UnitTierConfig strict fail-closed & retention ===");
        testP1_1(repoConfig);

        System.out.println("=== Suite 2: P1-3 AuthorityPortEngine fault-injection ===");
        testP1_3();

        System.out.println("=== Suite 3: P1-4 Pause lock 5-case fail-closed ===");
        testP1_4();

        System.out.println("=== Suite 4: P2-A Cross-session client tooltip isolation ===");
        testP2_A(repoConfig);

        System.out.println("=== Suite 5: P1-3 Four Item Conservation Counterexamples ===");
        testP1_3_Conservation();

        System.out.println("ALL M2.1 JAVA REGRESSION TESTS PASSED (" + passed + " assertions)");
    }

    private static void testP1_1(Path repoConfig) throws Exception {
        Path tmpDir = Files.createTempDirectory("cmnh_m21_unit_tier_test_");
        try {
            UnitTierConfig.resetForTest();
            Path missing = tmpDir.resolve("does_not_exist.json");
            check(!UnitTierConfig.reloadFromPath(missing), "cold-start missing file rejected");
            check(!UnitTierConfig.isConfigLoaded(), "missing file leaves config UNLOADED");
            check(!Files.exists(missing), "missing file is NOT auto-created with weak defaults");

            String[][] badCases = {
                    {"empty_obj.json", "{}"},
                    {"legacy_empty_rules.json", "{\"rules\":[]}"},
                    {"missing_banned_items.json", "{\"rules\":[{\"match\":\"minecraft:diamond\",\"minTier\":2}]}"},
                    {"empty_banned_items.json", "{\"banned_items\":[],\"rules\":[{\"match\":\"minecraft:diamond\",\"minTier\":2}]}"},
                    {"min_tier_6.json", "{\"banned_items\":[\"avaritia:infinity_catalyst\"],\"rules\":[{\"match\":\"minecraft:bedrock\",\"minTier\":6}]}"},
            };
            for (String[] bc : badCases) {
                Path p = tmpDir.resolve(bc[0]);
                Files.writeString(p, bc[1], StandardCharsets.UTF_8);
                check(!UnitTierConfig.reloadFromPath(p), "cold-start rejects " + bc[0]);
                check(!UnitTierConfig.isConfigLoaded(), bc[0] + " keeps config UNLOADED");
            }

            // Now load real repository unit_tiers.json
            check(UnitTierConfig.reloadFromPath(repoConfig), "real unit_tiers.json loads cleanly");
            check(UnitTierConfig.isConfigLoaded(), "real unit_tiers.json marks config loaded");
            ModNetwork.TierPolicyPayload snapBefore = UnitTierConfig.toClientPayload();
            check(snapBefore.valid() && snapBefore.ruleMatches().size() >= 253 && snapBefore.bannedExact().size() >= 120,
                    "loaded snapshot has expected rules (" + snapBefore.ruleMatches().size() + ") & bans (" + snapBefore.bannedExact().size() + ")");

            // Subsequent invalid reloads MUST fail AND preserve the previous valid snapshot
            check(!UnitTierConfig.reloadFromPath(missing), "hot-reload missing file rejected");
            for (String[] bc : badCases) {
                Path p = tmpDir.resolve(bc[0]);
                check(!UnitTierConfig.reloadFromPath(p), "hot-reload rejects " + bc[0]);
                check(UnitTierConfig.isConfigLoaded(), "hot-reload " + bc[0] + " preserves loaded state");
                ModNetwork.TierPolicyPayload snapAfter = UnitTierConfig.toClientPayload();
                check(snapAfter.equals(snapBefore), "hot-reload " + bc[0] + " retains exact previous snapshot");
            }
        } finally {
            try (var stream = Files.list(tmpDir)) {
                stream.forEach(p -> { try { Files.deleteIfExists(p); } catch (Exception ignored) { } });
            }
            Files.deleteIfExists(tmpDir);
        }
    }

    private static void testP1_3() {
        BlockPos pos = new BlockPos(0, 64, 0);
        String targetId = "minecraft:diamond";
        String validSig = "v1:" + "a".repeat(64);

        // Real vanilla ItemStacks after official Bootstrap.bootStrap()
        ItemStack sample = new ItemStack(Items.DIAMOND, 2);
        ItemStack cat = new ItemStack(Items.NETHER_STAR, 1);
        ItemStack disk = new ItemStack(Items.BOOK, 1);

        // Fault 1: rollback already returned items, then persister throws -> ZERO duplicate refunds!
        {
            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1) {
                private boolean armed = false;
                @Override
                public void setStackInSlot(int slot, ItemStack stack) {
                    if (!armed) {
                        super.setStackInSlot(slot, stack);
                        armed = true;
                        return;
                    }
                    // Simulate write failure before mutating slot
                    throw new RuntimeException("simulated pre-write failure");
                }
            };
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { throw new RuntimeException("simulated persist failure after rollback"); },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on failed write"); }
            );
            check(inputs.getStackInSlot(0).getCount() == 2, "Fault 1: sample refunded ONCE (count=2, no duplicate)");
            check(catalyst.getStackInSlot(0).getCount() == 1, "Fault 1: catalyst refunded ONCE (count=1, no duplicate)");
            check(res.pendingRefunds().isEmpty(), "Fault 1: no stray pendingRefunds when slots accepted single rollback");
            check(DiskData.entries(units.getStackInSlot(0)).isEmpty(), "Fault 1: target disk remains unmodified");
        }

        // Fault 2: disk write takes effect in stacks[], THEN onContentsChanged throws -> NO refund (no free activation)!
        {
            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1) {
                private boolean armed = false;
                @Override
                protected void onContentsChanged(int slot) {
                    if (armed) {
                        throw new RuntimeException("simulated post-write onContentsChanged boom");
                    }
                    armed = true;
                }
            };
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);
            AtomicInteger fbCalls = new AtomicInteger();

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> fbCalls.incrementAndGet()
            );
            check(DiskData.entries(units.getStackInSlot(0)).contains(targetId), "Fault 2: written disk commit preserved");
            check(inputs.getStackInSlot(0).getCount() == 1, "Fault 2: sample stayed consumed (count=1, no free activation)");
            check(catalyst.getStackInSlot(0).isEmpty(), "Fault 2: catalyst stayed consumed (count=0, no free activation)");
            check(res.pendingRefunds().isEmpty(), "Fault 2: zero pending refunds");
            check(fbCalls.get() == 1, "Fault 2: post-commit feedback ran once");
        }

        // Fault 3: callback swaps in a DIFFERENT disk when write fails -> NEVER overwrite swapped disk & fail-closed halt!
        {
            ItemStack otherDisk = new ItemStack(Items.BOOK, 1);
            DiskData.addEntry(otherDisk, "minecraft:emerald");

            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1) {
                private boolean armed = false;
                @Override
                public void setStackInSlot(int slot, ItemStack stack) {
                    if (!armed) {
                        super.setStackInSlot(slot, stack);
                        armed = true;
                        return;
                    }
                    // Swap in a different disk and throw
                    super.setStackInSlot(slot, otherDisk.copy());
                    throw new RuntimeException("simulated callback swapped disk");
                }
            };
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on swapped/uncertain state"); }
            );
            List<String> slotEntries = DiskData.entries(units.getStackInSlot(0));
            check(slotEntries.equals(List.of("minecraft:emerald")),
                    "Fault 3: swapped-in foreign disk preserved untouched (never overwritten)");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(res.catalystPauseSig()),
                    "Fault 3: uncertain write state halts with FAIL_CLOSED_PAUSE_SIG");
        }

        // Fault 4: post-commit feedback throws -> NEVER roll back inventory or undo activated disk!
        {
            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1);
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> true, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> { throw new RuntimeException("simulated feedback crash"); }
            );
            check(DiskData.entries(units.getStackInSlot(0)).contains(targetId), "Fault 4: activated disk intact after feedback crash");
            check(inputs.getStackInSlot(0).getCount() == 1, "Fault 4: sample NOT rolled back after feedback crash");
            check(catalyst.getStackInSlot(0).isEmpty(), "Fault 4: catalyst NOT rolled back after feedback crash");
            check(validSig.equals(res.catalystPauseSig()), "Fault 4: persisted pause signature preserved");
            check(res.pendingRefunds().isEmpty(), "Fault 4: zero refunds created on feedback crash");
        }

        // Fault 5 (Counterexample ①): inputs.extractItem deducts 1 THEN onContentsChanged throws -> sample recovered, 0 swallowed!
        {
            AtomicInteger extractThrowOnSecondChange = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9) {
                @Override
                protected void onContentsChanged(int slot) {
                    if (extractThrowOnSecondChange.incrementAndGet() == 2) {
                        throw new RuntimeException("simulated onContentsChanged crash on sample extract");
                    }
                }
            };
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1);
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on extract crash"); }
            );
            int totalSamples = inputs.getStackInSlot(0).getCount()
                    + res.pendingRefunds().stream().filter(r -> !r.isCorrupted() && r.stack().is(Items.DIAMOND)).mapToInt(r -> r.stack().getCount()).sum();
            check(totalSamples == 2, "Fault 5 (Counterexample 1): sample never swallowed on extractItem callback crash (total=" + totalSamples + ")");
            check(catalyst.getStackInSlot(0).getCount() == 1, "Fault 5 (Counterexample 1): catalyst untouched (count=1)");
            check(DiskData.entries(units.getStackInSlot(0)).isEmpty(), "Fault 5 (Counterexample 1): disk untouched");
        }

        // Fault 6 (Counterexample ②): catalyst.extractItem deducts 1 THEN onContentsChanged throws -> BOTH sample & catalyst recovered!
        {
            AtomicInteger catChanges = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1) {
                @Override
                protected void onContentsChanged(int slot) {
                    if (catChanges.incrementAndGet() == 2) {
                        throw new RuntimeException("simulated onContentsChanged crash on catalyst extract");
                    }
                }
            };
            ItemStackHandler units = new ItemStackHandler(1);
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on catalyst extract crash"); }
            );
            int totalSamples = inputs.getStackInSlot(0).getCount()
                    + res.pendingRefunds().stream().filter(r -> !r.isCorrupted() && r.stack().is(Items.DIAMOND)).mapToInt(r -> r.stack().getCount()).sum();
            int totalCats = catalyst.getStackInSlot(0).getCount()
                    + res.pendingRefunds().stream().filter(r -> !r.isCorrupted() && r.stack().is(Items.NETHER_STAR)).mapToInt(r -> r.stack().getCount()).sum();
            check(totalSamples == 2, "Fault 6 (Counterexample 2): sample recovered (total=" + totalSamples + ")");
            check(totalCats == 1, "Fault 6 (Counterexample 2): catalyst recovered (total=" + totalCats + ")");
            check(DiskData.entries(units.getStackInSlot(0)).isEmpty(), "Fault 6 (Counterexample 2): disk untouched");
        }

        // Fault 7 (Counterexample ③): write fails -> refund sample throws in onContentsChanged AFTER landing -> catalyst STILL refunded & no duplicate sample!
        {
            AtomicInteger inputChanges = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9) {
                @Override
                protected void onContentsChanged(int slot) {
                    // 1=setup, 2=extract, 3=refund insert -> throw AFTER sample landed back in slot!
                    if (inputChanges.incrementAndGet() == 3) {
                        throw new RuntimeException("simulated onContentsChanged crash during sample rollback");
                    }
                }
            };
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1) {
                private boolean armed = false;
                @Override
                public void setStackInSlot(int slot, ItemStack stack) {
                    if (!armed) {
                        super.setStackInSlot(slot, stack);
                        armed = true;
                        return;
                    }
                    throw new RuntimeException("simulated pre-write failure");
                }
            };
            inputs.setStackInSlot(0, sample.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on failed write"); }
            );
            check(inputs.getStackInSlot(0).getCount() == 2, "Fault 7 (Counterexample 3): sample back in slot (count=2)");
            check(catalyst.getStackInSlot(0).getCount() == 1, "Fault 7 (Counterexample 3): catalyst STILL refunded despite sample callback crash (count=1)");
            check(res.pendingRefunds().isEmpty(), "Fault 7 (Counterexample 3): zero duplicate items queued into pendingRefunds");
        }

        // Fault 8 (Counterexample ④): repayPendingRefunds with [1 diamond, 1 emerald], 2nd insert throws AFTER landing -> NO doubling on retry!
        {
            AtomicInteger insertCount = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9) {
                @Override
                protected void onContentsChanged(int slot) {
                    if (insertCount.incrementAndGet() == 2) {
                        throw new RuntimeException("simulated onContentsChanged crash on 2nd refund repayment");
                    }
                }
            };
            ItemStackHandler catalyst = new ItemStackHandler(1);
            List<AuthorityPortEngine.RefundEntry> persistedQueue = new ArrayList<>(List.of(
                    AuthorityPortEngine.RefundEntry.ofValid(new ItemStack(Items.DIAMOND, 1)),
                    AuthorityPortEngine.RefundEntry.ofValid(new ItemStack(Items.EMERALD, 1))
            ));
            AtomicInteger persistCalls = new AtomicInteger(0);
            AuthorityPortEngine.StatePersister persister = (p, s, r) -> {
                persistCalls.incrementAndGet();
                persistedQueue.clear();
                persistedQueue.addAll(r);
            };

            AuthorityPortEngine.RepayOutcome r1 = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedQueue, 0, "", persister, null
            );
            check(r1.remainingRefunds().isEmpty(), "Fault 8 (Counterexample 4): both repaid items settled immediately despite 2nd callback crash");
            check(persistedQueue.isEmpty() && persistCalls.get() == 4, "Fault 8 (Counterexample 4): WAL + commit persisted for both items (4 calls) and cleared queue");
            // Simulate next tick retry using persistedQueue
            AuthorityPortEngine.RepayOutcome r2 = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedQueue, 0, r1.pauseSig(), persister, null
            );
            int diamonds = 0, emeralds = 0;
            for (int s = 0; s < inputs.getSlots(); s++) {
                ItemStack st = inputs.getStackInSlot(s);
                if (st.is(Items.DIAMOND)) diamonds += st.getCount();
                if (st.is(Items.EMERALD)) emeralds += st.getCount();
            }
            check(diamonds == 1 && emeralds == 1 && r2.remainingRefunds().isEmpty(),
                    "Fault 8 (Counterexample 4): zero item doubling after retry (diamonds=" + diamonds + ", emeralds=" + emeralds + ")");
        }

        // Fault 9 (Counterexample ⑤): disk write succeeds, then shouldArmExhaustionPause throws -> UNVERIFIED_LOCK ALREADY persisted!
        {
            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1);
            inputs.setStackInSlot(0, sample.copy());
            inputs.setStackInSlot(1, new ItemStack(Items.EMERALD, 5));
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AtomicInteger persistCount = new AtomicInteger(0);
            AtomicReference<String> lastPersistedSig = new AtomicReference<>("");

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, sample.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> { throw new RuntimeException("simulated shouldArmExhaustionPause boom"); },
                    () -> validSig,
                    (p, s, r) -> {
                        persistCount.incrementAndGet();
                        lastPersistedSig.set(s);
                    },
                    null,
                    (id, sig) -> { }
            );
            check(DiskData.entries(units.getStackInSlot(0)).contains(targetId), "Fault 9 (Counterexample 5): disk commit preserved");
            check(persistCount.get() >= 1, "Fault 9 (Counterexample 5): fail-closed lock persisted before pause evaluation (" + persistCount.get() + ")");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(lastPersistedSig.get()),
                    "Fault 9 (Counterexample 5): persisted lock is UNVERIFIED_LOCK (never bare-unlocked)");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(res.catalystPauseSig()),
                    "Fault 9 (Counterexample 5): returned pauseSig is UNVERIFIED_LOCK");
            check(AuthorityPortEngine.isBrokenPauseLock(res.catalystPauseSig()),
                    "Fault 9 (Counterexample 5): isBrokenPauseLock distinguishes UNVERIFIED_LOCK from normal v1 pause");
        }
    }

    private static void testP1_4() {
        String key = "NaidouCatalystPauseSig";
        String sigA = "v1:" + "0123456789abcdef".repeat(4);
        String sigB = "v1:" + "fedcba9876543210".repeat(4);

        // Case 1: absent field -> unlocked
        CompoundTag absent = new CompoundTag();
        String sAbsent = AuthorityPortEngine.readPersistedPauseSig(absent, key);
        check(sAbsent.isEmpty(), "P1-4 Case 1: absent key reads empty (unlocked)");
        check(!AuthorityPortEngine.shouldStayPaused(sAbsent, sigA), "P1-4 Case 1: absent key does NOT pause");

        // Case 2: legacy raw signature -> UNVERIFIED_LOCK, stays paused even against valid sig
        CompoundTag legacy = new CompoundTag();
        legacy.putString(key, "0=minecraft:diamond*63#12345;|0=;|0=simcreative:general_disk_5*1;");
        String sLegacy = AuthorityPortEngine.readPersistedPauseSig(legacy, key);
        check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(sLegacy), "P1-4 Case 2: legacy lock -> UNVERIFIED_LOCK");
        check(AuthorityPortEngine.shouldStayPaused(sLegacy, sigA), "P1-4 Case 2: legacy lock stays fail-closed paused");

        // Case 3: truncated v1:bad and unknown version v2:... -> UNVERIFIED_LOCK, stays paused
        CompoundTag trunc = new CompoundTag();
        trunc.putString(key, "v1:bad");
        String sTrunc = AuthorityPortEngine.readPersistedPauseSig(trunc, key);
        check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(sTrunc), "P1-4 Case 3a: truncated v1:bad -> UNVERIFIED_LOCK");
        check(AuthorityPortEngine.shouldStayPaused(sTrunc, sigA), "P1-4 Case 3a: truncated lock stays paused");

        CompoundTag v2 = new CompoundTag();
        v2.putString(key, "v2:" + "0123456789abcdef".repeat(4));
        String sV2 = AuthorityPortEngine.readPersistedPauseSig(v2, key);
        check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(sV2), "P1-4 Case 3b: unknown v2 lock -> UNVERIFIED_LOCK");
        check(AuthorityPortEngine.shouldStayPaused(sV2, sigA), "P1-4 Case 3b: unknown v2 lock stays paused");

        // Case 4: wrong NBT type (IntTag) and blank string -> UNVERIFIED_LOCK, stays paused
        CompoundTag wrongType = new CompoundTag();
        wrongType.putInt(key, 42);
        String sWrong = AuthorityPortEngine.readPersistedPauseSig(wrongType, key);
        check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(sWrong), "P1-4 Case 4a: IntTag lock -> UNVERIFIED_LOCK");
        check(AuthorityPortEngine.shouldStayPaused(sWrong, sigA), "P1-4 Case 4a: IntTag lock stays paused");

        CompoundTag blankStr = new CompoundTag();
        blankStr.putString(key, "");
        String sBlank = AuthorityPortEngine.readPersistedPauseSig(blankStr, key);
        check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(sBlank), "P1-4 Case 4b: empty StringTag present -> UNVERIFIED_LOCK");
        check(AuthorityPortEngine.shouldStayPaused(sBlank, sigA), "P1-4 Case 4b: empty StringTag stays paused");

        // Case 5: valid v1 equal vs different vs unreadable current
        CompoundTag valid = new CompoundTag();
        valid.putString(key, sigA);
        String sValid = AuthorityPortEngine.readPersistedPauseSig(valid, key);
        check(sigA.equals(sValid), "P1-4 Case 5: valid v1 reads verbatim");
        check(AuthorityPortEngine.shouldStayPaused(sValid, sigA), "P1-4 Case 5a: valid v1 equal -> stays paused");
        check(AuthorityPortEngine.shouldStayPaused(sValid, null), "P1-4 Case 5b: valid v1 vs null current -> stays paused");
        check(!AuthorityPortEngine.shouldStayPaused(sValid, sigB), "P1-4 Case 5c: valid v1 different -> unlocks on verified edit");
        check(!AuthorityPortEngine.isBrokenPauseLock(sValid), "P2-B: valid v1 is NOT broken lock");
        check(AuthorityPortEngine.isBrokenPauseLock(sLegacy), "P2-B: UNVERIFIED_LOCK IS broken lock");
    }

    private static void testP2_A(Path repoConfig) {
        ItemStack diamond = new ItemStack(Items.DIAMOND, 1);

        // 1. Load local singleplayer policy (diamond is allowed on Tier V)
        UnitTierConfig.resetForTest();
        check(UnitTierConfig.reloadFromPath(repoConfig), "P2-A: local policy loaded");
        check(UnitTierConfig.checkForClientTooltip(diamond, 5).equals(Optional.of(UnitTierConfig.Eligibility.ALLOWED)),
                "P2-A: diamond allowed under local singleplayer policy");

        // 2. Even before ServerStoppedEvent clears local active, S2C synced server policy MUST win
        ModNetwork.TierPolicyPayload remoteBanDiamond = new ModNetwork.TierPolicyPayload(
                true,
                List.of("avaritia:infinity_catalyst", "minecraft:diamond"),
                List.of(),
                List.of(),
                List.of(),
                List.of("minecraft:nether_star"),
                List.of(5)
        );
        UnitTierConfig.applyClientSnapshot(remoteBanDiamond);
        check(UnitTierConfig.checkForClientTooltip(diamond, 5).equals(Optional.of(UnitTierConfig.Eligibility.BANNED)),
                "P2-A: S2C synced policy banning diamond strictly overrides stale local active -> BANNED");

        // 3. Server pushes invalid policy snapshot -> client MUST see CONFIG_INVALID (not stale ALLOWED!)
        ModNetwork.TierPolicyPayload remoteInvalid = new ModNetwork.TierPolicyPayload(
                false, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()
        );
        UnitTierConfig.applyClientSnapshot(remoteInvalid);
        check(UnitTierConfig.checkForClientTooltip(diamond, 5).equals(Optional.of(UnitTierConfig.Eligibility.CONFIG_INVALID)),
                "P2-A: S2C invalid policy snapshot returns CONFIG_INVALID (never polluted by stale local active)");

        // 4. ServerStoppedEvent + client logout clear both snapshots -> empty (no cross-session bleed)
        UnitTierConfig.clearServerSnapshot();
        UnitTierConfig.clearClientSnapshot();
        check(!UnitTierConfig.isConfigLoaded(), "P2-A: clearServerSnapshot resets server active to UNLOADED");
        check(UnitTierConfig.checkForClientTooltip(diamond, 5).isEmpty(),
                "P2-A: after server stop + client logout, tooltip snapshot is empty (zero cross-session bleed)");
    }

    private static int countItem(ItemStackHandler handler, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int s = 0; s < handler.getSlots(); s++) {
            ItemStack st = handler.getStackInSlot(s);
            if (!st.isEmpty() && st.is(item)) total += st.getCount();
        }
        return total;
    }

    private static void testP1_3_Conservation() {
        BlockPos pos = new BlockPos(0, 64, 0);
        String targetId = "minecraft:diamond";
        String validSig = "v1:" + "b".repeat(64);
        HolderLookup.Provider registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

        ItemStack oneDiamond = new ItemStack(Items.DIAMOND, 1);
        ItemStack twoDiamonds = new ItemStack(Items.DIAMOND, 2);
        ItemStack cat = new ItemStack(Items.NETHER_STAR, 1);
        ItemStack disk = new ItemStack(Items.BOOK, 1);

        // Conservation ①: slot 0 refund insert throws in onContentsChanged AFTER landing AND getStackInSlot(0) throws ONCE
        // -> MUST stop cross-slot retry immediately (slot 1 stays EMPTY), total diamonds <= 1, record unverified + UNVERIFIED_LOCK
        {
            AtomicInteger inputChanges = new AtomicInteger(0);
            AtomicInteger readThrowOnce = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9) {
                @Override
                protected void onContentsChanged(int slot) {
                    // 1=setup, 2=extract, 3=rollback insert into slot 0 -> throw AFTER landing
                    if (slot == 0 && inputChanges.incrementAndGet() == 3) {
                        readThrowOnce.set(1);
                        throw new RuntimeException("simulated onContentsChanged crash on slot 0 rollback");
                    }
                }

                @Override
                public ItemStack getStackInSlot(int slot) {
                    if (slot == 0 && readThrowOnce.compareAndSet(1, 0)) {
                        throw new RuntimeException("simulated one-shot getStackInSlot(0) read-back failure");
                    }
                    return super.getStackInSlot(slot);
                }
            };
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1) {
                private boolean armed = false;
                @Override
                public void setStackInSlot(int slot, ItemStack stack) {
                    if (!armed) {
                        super.setStackInSlot(slot, stack);
                        armed = true;
                        return;
                    }
                    throw new RuntimeException("simulated pre-write failure");
                }
            };
            inputs.setStackInSlot(0, oneDiamond.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AtomicReference<String> persistedSig = new AtomicReference<>("");
            List<AuthorityPortEngine.RefundEntry> persistedRefunds = new ArrayList<>();
            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, oneDiamond.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> {
                        persistedSig.set(s);
                        persistedRefunds.clear();
                        persistedRefunds.addAll(r);
                    },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on failed write"); }
            );

            int totalDiamonds = countItem(inputs, Items.DIAMOND);
            check(totalDiamonds <= 1 && totalDiamonds == 1,
                    "Conservation 1: total diamonds in inputs <= 1 (actual=" + totalDiamonds + ", no cross-slot dupe)");
            check(inputs.getStackInSlot(1).isEmpty(),
                    "Conservation 1: slot 1 stayed EMPTY (safeInsertBack stopped immediately on uncertain)");
            check(res.pendingRefunds().size() == 1 && res.pendingRefunds().get(0).isUnverified(),
                    "Conservation 1: uncertain remainder tagged as unverified audit-hold record");
            check(!res.pendingRefunds().get(0).isAutoRepayable(),
                    "Conservation 1: unverified record is NOT auto-repayable");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(res.catalystPauseSig())
                            && AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(persistedSig.get()),
                    "Conservation 1: UNVERIFIED_LOCK persisted immediately");

            // Verify NBT "Unverified": true round-trip
            CompoundTag encoded = AuthorityPortEngine.encodeRefundEntry(registries, res.pendingRefunds().get(0));
            check(encoded != null && encoded.getBoolean(AuthorityPortEngine.NBT_REFUND_UNVERIFIED),
                    "Conservation 1: NBT encodes \"Unverified\": true");
            AuthorityPortEngine.RefundEntry decoded = AuthorityPortEngine.decodeRefundEntry(registries, encoded);
            check(decoded.isUnverified() && decoded.stack().is(Items.DIAMOND) && decoded.stack().getCount() == 1,
                    "Conservation 1: NBT decode preserves unverified audit-hold flag and item");

            // Conservation ②: slots 1..8 full of stone then cleared, retry under UNVERIFIED_LOCK and even empty pauseSig
            // -> unverified entry NEVER auto-repaid, total diamonds stays <= 1; AND UNVERIFIED_LOCK blocks even valid entries!
            for (int s = 1; s < 9; s++) {
                inputs.setStackInSlot(s, new ItemStack(Items.STONE, 64));
            }
            AuthorityPortEngine.RepayOutcome rLocked = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedRefunds, 0, persistedSig.get(),
                    (p, s, r) -> { throw new AssertionError("persister must not be touched while under UNVERIFIED_LOCK"); },
                    null
            );
            check(countItem(inputs, Items.DIAMOND) <= 1 && rLocked.remainingRefunds().size() == 1,
                    "Conservation 2a: repayPendingRefunds under UNVERIFIED_LOCK skips replay completely");

            // Clear slots 1..8 and call repayPendingRefunds even with empty pauseSig -> unverified entry STILL skipped!
            for (int s = 1; s < 9; s++) {
                inputs.setStackInSlot(s, ItemStack.EMPTY);
            }
            AuthorityPortEngine.RepayOutcome rClearedSig = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedRefunds, 0, "",
                    (p, s, r) -> { },
                    null
            );
            check(countItem(inputs, Items.DIAMOND) == 1 && inputs.getStackInSlot(1).isEmpty()
                            && rClearedSig.remainingRefunds().size() == 1
                            && rClearedSig.remainingRefunds().get(0).isUnverified(),
                    "Conservation 2b: unverified entry is NEVER auto-repaid even when slots 1..8 are empty");

            // Also verify UNVERIFIED_LOCK blocks even a normal valid entry from being replayed
            List<AuthorityPortEngine.RefundEntry> validQueue = List.of(AuthorityPortEngine.RefundEntry.ofValid(oneDiamond.copy()));
            AuthorityPortEngine.RepayOutcome rValidUnderLock = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, validQueue, 0, AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG,
                    (p, s, r) -> { throw new AssertionError("must not persist/repay valid queue under UNVERIFIED_LOCK"); },
                    null
            );
            check(countItem(inputs, Items.DIAMOND) == 1 && rValidUnderLock.remainingRefunds().size() == 1
                            && AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(rValidUnderLock.pauseSig()),
                    "Conservation 2c: broken lock check precedes refund repayment (blocks even valid queue)");
        }

        // Conservation ③: 2 diamonds in slot 0, extract 1 triggers callback that relocates remaining 1 diamond to slot 1 and throws
        // -> slot 0 becomes empty (delta == 2 != 1): MUST NOT refund 2! Total inventory diamonds stays 1, + 1 unverified audit = 2 (NEVER 3!)
        {
            AtomicInteger changes = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9) {
                @Override
                protected void onContentsChanged(int slot) {
                    // 1=setup(2 diamonds in slot 0), 2=extract(1 left in slot 0) -> move remaining 1 to slot 1 & throw!
                    if (slot == 0 && changes.incrementAndGet() == 2) {
                        ItemStack leftover = stacks.get(0).copy();
                        stacks.set(0, ItemStack.EMPTY);
                        stacks.set(1, leftover);
                        throw new RuntimeException("simulated callback relocated remaining sample to slot 1");
                    }
                }
            };
            ItemStackHandler catalyst = new ItemStackHandler(1);
            ItemStackHandler units = new ItemStackHandler(1);
            inputs.setStackInSlot(0, twoDiamonds.copy());
            catalyst.setStackInSlot(0, cat.copy());
            units.setStackInSlot(0, disk.copy());

            ItemStack updated = disk.copy();
            DiskData.addEntry(updated, targetId);

            AuthorityPortEngine.TickResult res = AuthorityPortEngine.executeCatalystCommit(
                    pos, inputs, 0, twoDiamonds.copy(), targetId,
                    catalyst, 0, cat.copy(),
                    units, 0, disk.copy(), updated,
                    List.of(),
                    () -> false, () -> validSig,
                    (p, s, r) -> { },
                    null,
                    (id, sig) -> { throw new AssertionError("feedback must not fire on extract relocation crash"); }
            );
            int invDiamonds = countItem(inputs, Items.DIAMOND);
            int auditDiamonds = res.pendingRefunds().stream()
                    .filter(r -> r.isUnverified() && r.stack().is(Items.DIAMOND))
                    .mapToInt(r -> r.stack().getCount())
                    .sum();
            check(invDiamonds == 1 && inputs.getStackInSlot(0).isEmpty() && inputs.getStackInSlot(1).getCount() == 1,
                    "Conservation 3: refusing delta>1 auto-refund keeps inventory diamonds == 1 (never inflated to 3)");
            check(auditDiamonds == 1 && (invDiamonds + auditDiamonds) == 2,
                    "Conservation 3: capped 1-item unverified audit record keeps total accounted == 2 (never 3)");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(res.catalystPauseSig()),
                    "Conservation 3: delta>1 halts with UNVERIFIED_LOCK");
            check(catalyst.getStackInSlot(0).getCount() == 1 && DiskData.entries(units.getStackInSlot(0)).isEmpty(),
                    "Conservation 3: catalyst and disk untouched");
        }

        // Conservation ④a: repayPendingRefunds WAL pre-commit persist throws -> MUST NOT call insertItem!
        {
            AtomicInteger insertCalls = new AtomicInteger(0);
            ItemStackHandler inputs = new ItemStackHandler(9) {
                @Override
                public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    if (!simulate) insertCalls.incrementAndGet();
                    return super.insertItem(slot, stack, simulate);
                }
            };
            ItemStackHandler catalyst = new ItemStackHandler(1);
            List<AuthorityPortEngine.RefundEntry> persistedQueue = new ArrayList<>(List.of(
                    AuthorityPortEngine.RefundEntry.ofValid(oneDiamond.copy())
            ));

            AuthorityPortEngine.RepayOutcome out = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedQueue, 0, "",
                    (p, s, r) -> { throw new RuntimeException("simulated WAL pre-commit persist failure"); },
                    null
            );
            check(insertCalls.get() == 0 && countItem(inputs, Items.DIAMOND) == 0,
                    "Conservation 4a: WAL persist failure aborts BEFORE insertItem (0 items inserted)");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(out.pauseSig()),
                    "Conservation 4a: WAL persist failure halts with UNVERIFIED_LOCK");
            check(persistedQueue.size() == 1 && countItem(inputs, Items.DIAMOND) + persistedQueue.get(0).stack().getCount() == 1,
                    "Conservation 4a: total diamonds across inventory + persisted store == 1");
        }

        // Conservation ④b: WAL succeeds, insertItem lands 1 diamond, THEN post-insert commit persist throws
        // -> persisted store holds WAL's [Unverified(1 diamond)] + UNVERIFIED_LOCK; simulated reload NEVER replays a 2nd diamond!
        {
            ItemStackHandler inputs = new ItemStackHandler(9);
            ItemStackHandler catalyst = new ItemStackHandler(1);
            List<AuthorityPortEngine.RefundEntry> persistedQueue = new ArrayList<>(List.of(
                    AuthorityPortEngine.RefundEntry.ofValid(oneDiamond.copy())
            ));
            AtomicReference<String> persistedSig = new AtomicReference<>("");
            AtomicInteger persistAttempt = new AtomicInteger(0);

            AuthorityPortEngine.RepayOutcome out1 = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedQueue, 0, "",
                    (p, s, r) -> {
                        int n = persistAttempt.incrementAndGet();
                        if (n == 2) {
                            throw new RuntimeException("simulated post-insert commit persist failure");
                        }
                        persistedSig.set(s);
                        persistedQueue.clear();
                        persistedQueue.addAll(r);
                    },
                    null
            );
            check(countItem(inputs, Items.DIAMOND) == 1,
                    "Conservation 4b: item landed once in inventory");
            check(AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(out1.pauseSig())
                            && AuthorityPortEngine.FAIL_CLOSED_PAUSE_SIG.equals(persistedSig.get()),
                    "Conservation 4b: persisted store retains WAL UNVERIFIED_LOCK");
            check(persistedQueue.size() == 1 && persistedQueue.get(0).isUnverified(),
                    "Conservation 4b: persisted store holds WAL unverified audit-hold record (not valid auto-repayable)");

            // Simulate full chunk reload using persistedQueue + persistedSig (and even with cleared sig) -> ZERO doubling!
            AuthorityPortEngine.RepayOutcome reload1 = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedQueue, 0, persistedSig.get(),
                    (p, s, r) -> { },
                    null
            );
            AuthorityPortEngine.RepayOutcome reload2 = AuthorityPortEngine.repayPendingRefunds(
                    pos, inputs, catalyst, persistedQueue, 0, "",
                    (p, s, r) -> { },
                    null
            );
            check(countItem(inputs, Items.DIAMOND) == 1
                            && reload1.remainingRefunds().size() == 1
                            && reload2.remainingRefunds().size() == 1,
                    "Conservation 4b: simulated reload after post-commit crash NEVER issues a 2nd diamond (count=1)");
        }
    }
}
