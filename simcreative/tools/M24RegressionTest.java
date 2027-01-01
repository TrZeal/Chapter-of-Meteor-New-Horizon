import com.cmnh.curvymagic.space.SpaceMultiblockEngine;
import com.cmnh.curvymagic.space.W4FtbBridge;
import com.cmnh.curvymagic.space.W4ProductionLedger;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.RewardClaimType;
import dev.ftb.mods.ftbquests.quest.reward.XPReward;
import dev.ftb.mods.ftbquests.quest.task.AdvancementTask;
import dev.ftb.mods.ftbquests.quest.task.CustomTask;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import dev.ftb.mods.ftblibrary.snbt.SNBTCompoundTag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Offline JVM regression suite for v0.2.0 M2.4 (W4 Astral Mana Tower + Four-Phase Stardust +
 * Magical Industry + Team Production Ownership Ledger) against real NeoForge 21.1.268 + CMNHcore-0.16.0.jar.
 */
public final class M24RegressionTest {
    private static int passed = 0;

    private static void check(boolean cond, String label) {
        if (!cond) {
            throw new AssertionError("FAILED: " + label);
        }
        passed++;
        System.out.println("  OK: " + label);
    }

    static class MemStore implements SpaceMultiblockEngine.StateStore {
        CompoundTag tag = new CompoundTag();
        final String dimId;
        int dirtyCalls = 0;
        Runnable onBeforeWrite = null;

        MemStore(String dimId) { this.dimId = dimId; }

        @Override public CompoundTag getCustomData() { return tag; }
        @Override public void setCustomData(CompoundTag t) {
            if (onBeforeWrite != null) onBeforeWrite.run();
            this.tag = t != null ? t.copy() : new CompoundTag();
        }
        @Override public void markDirty() { dirtyCalls++; }
        @Override public String dimensionId() { return dimId; }
    }

    static class MemEnergy implements SpaceMultiblockEngine.EnergyPort {
        long stored;
        final long max;
        final long maxExtractPerTick;
        long totalDrained = 0L;

        MemEnergy(long stored, long max, long maxExtractPerTick) {
            this.stored = stored;
            this.max = max;
            this.maxExtractPerTick = maxExtractPerTick;
        }

        @Override public long getEnergyStored() { return stored; }
        @Override public long getMaxEnergyStored() { return max; }
        @Override public long extractEnergy(long maxExtract, boolean simulate) {
            long take = Math.min(Math.min(stored, maxExtractPerTick), Math.max(0L, maxExtract));
            if (!simulate) {
                stored -= take;
                totalDrained += take;
            }
            return take;
        }
        @Override public void markDirty() {}
    }

    static class MemSource implements SpaceMultiblockEngine.SourcePort {
        int amount;
        final int max;
        int totalExtracted = 0;
        boolean failExtractAfterTake = false;
        boolean failReceive = false;

        MemSource(int amount, int max) {
            this.amount = amount;
            this.max = max;
        }

        @Override public int getSource() { return amount; }
        @Override public int getMaxSource() { return max; }
        @Override public int extractSource(int req, boolean simulate) {
            int take = Math.min(amount, Math.max(0, req));
            if (!simulate) {
                amount -= take;
                totalExtracted += take;
                if (failExtractAfterTake) {
                    failExtractAfterTake = false;
                    throw new RuntimeException("simulated SourcePort extract callback failure");
                }
            }
            return take;
        }
        @Override public int receiveSource(int req, boolean simulate) {
            if (failReceive) throw new RuntimeException("simulated SourcePort receive failure");
            int put = Math.min(max - amount, Math.max(0, req));
            if (!simulate) amount += put;
            return put;
        }
        @Override public void markDirty() {}
    }

    static class MemMana implements SpaceMultiblockEngine.ManaPort {
        int amount;
        final int max;
        int totalExtracted = 0;
        boolean failExtractAfterTake = false;
        boolean failReceiveAfterPut = false;

        MemMana(int amount, int max) {
            this.amount = amount;
            this.max = max;
        }

        @Override public int getMana() { return amount; }
        @Override public int getMaxMana() { return max; }
        @Override public int extractMana(int req, boolean simulate) {
            int take = Math.min(amount, Math.max(0, req));
            if (!simulate) {
                amount -= take;
                totalExtracted += take;
                if (failExtractAfterTake) {
                    failExtractAfterTake = false;
                    throw new RuntimeException("simulated ManaPort extract callback failure");
                }
            }
            return take;
        }
        @Override public int receiveMana(int req, boolean simulate) {
            int put = Math.min(max - amount, Math.max(0, req));
            if (!simulate) {
                amount += put;
                if (failReceiveAfterPut) {
                    failReceiveAfterPut = false;
                    throw new RuntimeException("simulated ManaPort receive callback failure");
                }
            }
            return put;
        }
        @Override public void markDirty() {}
    }

    private static int countItem(ItemStackHandler h, Item item) {
        int total = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack st = h.getStackInSlot(i);
            if (!st.isEmpty() && st.is(item)) total += st.getCount();
        }
        return total;
    }

    private static void registerW4StandInRecipe() {
        SpaceMultiblockEngine.clearAllRecipes();
        // Exact W4 numbers: 8+8+4+4+4 items, 24,000 Source, 480,000 Mana, 6,000,000 FE/t x 600t = 3.6B FE -> 6 outputs
        // Using vanilla registered items in standalone JVM where KubeJS/mod registries are not booted.
        SpaceMultiblockEngine.registerAuthorizedFactoryRecipe(
            "cmnh:factory/w4/stardust",
            SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER.toString(),
            null,
            List.of(
                "minecraft:poppy|8",
                "minecraft:glowstone_dust|8",
                "minecraft:amethyst_shard|4",
                "minecraft:lapis_lazuli|4",
                "minecraft:quartz|4"
            ),
            List.of(),
            List.of(),
            24_000,
            480_000,
            List.of("minecraft:nether_star|6"),
            6_000_000L,
            600,
            false,
            null,
            600
        );
    }

    private static void stockW4Inputs(ItemStackHandler in, int batches) {
        in.setStackInSlot(0, new ItemStack(Items.POPPY, 8 * batches));
        in.setStackInSlot(1, new ItemStack(Items.GLOWSTONE_DUST, 8 * batches));
        in.setStackInSlot(2, new ItemStack(Items.AMETHYST_SHARD, 4 * batches));
        in.setStackInSlot(3, new ItemStack(Items.LAPIS_LAZULI, 4 * batches));
        in.setStackInSlot(4, new ItemStack(Items.QUARTZ, 4 * batches));
    }

    private static int readU2(byte[] b, int p) {
        return ((b[p] & 0xFF) << 8) | (b[p + 1] & 0xFF);
    }

    private static int readS4(byte[] b, int p) {
        return ((b[p] & 0xFF) << 24) | ((b[p + 1] & 0xFF) << 16) | ((b[p + 2] & 0xFF) << 8) | (b[p + 3] & 0xFF);
    }

    private static void writeU2(byte[] b, int p, int v) {
        b[p] = (byte) ((v >>> 8) & 0xFF);
        b[p + 1] = (byte) (v & 0xFF);
    }

    private static void applyFtbTextColorAccessTransformer(Path outDir) throws Exception {
        // Pure JVM-spec (§4.1) patch applying ONLY FTB Library's documented META-INF/accesstransformer.cfg:
        //   public-f net.minecraft.network.chat.TextColor
        //   public-f net.minecraft.network.chat.TextColor NAMED_COLORS
        //   public net.minecraft.network.chat.TextColor <init>(ILjava/lang/String;)V
        String res = "net/minecraft/network/chat/TextColor.class";
        byte[] b;
        try (var in = M24RegressionTest.class.getClassLoader().getResourceAsStream(res)) {
            if (in == null) throw new IllegalStateException("Missing " + res + " on classpath");
            b = in.readAllBytes();
        }
        int p = 8; // skip magic(4) + minor(2) + major(2)
        int cpCount = readU2(b, p);
        p += 2;
        String[] utf8 = new String[cpCount];
        for (int i = 1; i < cpCount; i++) {
            int tag = b[p++] & 0xFF;
            switch (tag) {
                case 1 -> {
                    int len = readU2(b, p);
                    p += 2;
                    utf8[i] = new String(b, p, len, java.nio.charset.StandardCharsets.UTF_8);
                    p += len;
                }
                case 7, 8, 16, 19, 20 -> p += 2;
                case 15 -> p += 3;
                case 3, 4, 9, 10, 11, 12, 17, 18 -> p += 4;
                case 5, 6 -> { p += 8; i++; }
                default -> throw new IllegalStateException("Unknown constant pool tag " + tag);
            }
        }
        // Class access_flags: clear FINAL(0x10)|PRIVATE(0x02)|PROTECTED(0x04), set PUBLIC(0x01)
        writeU2(b, p, (readU2(b, p) & ~0x0016) | 0x0001);
        p += 6; // access_flags + this_class + super_class
        int ifCount = readU2(b, p);
        p += 2 + ifCount * 2;
        int fieldsCount = readU2(b, p);
        p += 2;
        for (int i = 0; i < fieldsCount; i++) {
            int fPos = p;
            int flags = readU2(b, p);
            String name = utf8[readU2(b, p + 2)];
            int attrCount = readU2(b, p + 6);
            if ("NAMED_COLORS".equals(name)) {
                writeU2(b, fPos, (flags & ~0x0016) | 0x0001);
            }
            p += 8;
            for (int a = 0; a < attrCount; a++) {
                int attrLen = readS4(b, p + 2);
                p += 6 + attrLen;
            }
        }
        int methodsCount = readU2(b, p);
        p += 2;
        for (int i = 0; i < methodsCount; i++) {
            int mPos = p;
            int flags = readU2(b, p);
            String name = utf8[readU2(b, p + 2)];
            String desc = utf8[readU2(b, p + 4)];
            int attrCount = readU2(b, p + 6);
            if ("<init>".equals(name) && "(ILjava/lang/String;)V".equals(desc)) {
                writeU2(b, mPos, (flags & ~0x0006) | 0x0001);
            }
            p += 8;
            for (int a = 0; a < attrCount; a++) {
                int attrLen = readS4(b, p + 2);
                p += 6 + attrLen;
            }
        }
        Path target = outDir.resolve(res);
        Files.createDirectories(target.getParent());
        Files.write(target, b);
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && "--apply-ftb-at".equals(args[0])) {
            applyFtbTextColorAccessTransformer(Path.of(args[1]));
            return;
        }
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        HolderLookup.Provider reg = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        BlockPos pos = new BlockPos(120, 72, -80);

        System.out.println("=== M2.4 Suite 1: W4 10 Consecutive Batches (4.8M Mana, 240K Source, 36B 64-bit FE -> 60 Stardust) ===");
        testSuite1_W4TenBatches(reg, pos);

        System.out.println("=== M2.4 Suite 2: W4 Fault Injection (Mana/Source Rollback, Output Full, Power Outage + Restart, Removal) ===");
        testSuite2_W4FaultsAndConservation(reg, pos);

        System.out.println("=== M2.4 Suite 3: W4 Ownership Matrix (Auth, Ledger Save/Load, Cross-Save Isolation, Team Leave/Switch, Spectator/Cheat Negatives) ===");
        testSuite3_W4OwnershipFullMatrix(reg, pos);

        System.out.println("=== M2.4 Suite 4: Magic Industry & Nine Authority Cards Non-Bypass Contract Verification ===");
        testSuite4_RecipesAndNonBypassContracts();

        System.out.println("=== M2.4 Suite 5: Round-1 Audit Closure (P0 Custom Quest TeamData Sync + Fail-Closed, P1-1 Pending Ledger, P1-2 copyActiveJob, P2-1 99% Cap) ===");
        testSuite5_AuditRound1Fixes(reg, pos);

        System.out.println("=== M2.4 Suite 6: Round-2 Audit Closure (Real FTB TeamData copyData/mergeData/Legacy/Deferred + 250t & Restart Durable Ledger + Locked computeStatus Owner) ===");
        testSuite6_AuditRound2RealFtbAndDurability(reg, pos);

        System.out.println("=== M2.4 Suite 7: Round-3 Audit Closure (Real Server-Side FTB Graph 03.11->05.20->06.12->07.1, Downstream Invalidation/Recovery & Prereq Guard) ===");
        testSuite7_AuditRound3ServerSideFtbGraphAndPrereqs(reg);

        System.out.println("=== M2.4 Suite 8: W4 Multi-Recipe Coexistence (Authorized Stardust Ledger vs Non-Authorized Keep Bulk) ===");
        testSuite8_W4MultiRecipeCoexistence(reg, pos);

        System.out.println("ALL M2.4 JAVA REGRESSION TESTS PASSED (" + passed + " assertions)");
    }

    private static void testSuite1_W4TenBatches(HolderLookup.Provider reg, BlockPos pos) {
        registerW4StandInRecipe();
        MemStore store = new MemStore("minecraft:overworld");
        W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();

        UUID alice = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        W4ProductionLedger.OwnerIdentity teamAOwner = W4ProductionLedger.teamOwner(teamA, "AstralPioneers");
        boolean authOk = SpaceMultiblockEngine.authorizeW4Initiator(
            store, alice, "Alice", false, false, teamAOwner, 100L
        );
        check(authOk, "W4 S1: Authorized non-spectator team member binds W4 controller cleanly");

        ItemStackHandler in = new ItemStackHandler(27);
        ItemStackHandler out = new ItemStackHandler(27);
        // 2x EV Energy Hatches (64M cap, 4,194,304 FE/t extract each -> 8,388,608 FE/t combined >= 6,000,000 FE/t)
        MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
        MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
        // Medium Source Hatch (80,000) & Medium Mana Hatch (800,000)
        MemSource src = new MemSource(80_000, 80_000);
        MemMana mana = new MemMana(800_000, 800_000);

        long tick = 0L;
        for (int batch = 0; batch < 10; batch++) {
            stockW4Inputs(in, 1);
            src.amount = 80_000;
            mana.amount = 800_000;
            // Tick 0 starts batch; 600 working ticks pay 6,000,000 FE/t = 3,600,000,000 FE
            int st0 = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", tick++, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(st0 == SpaceMultiblockEngine.STATUS_RUNNING, "W4 S1 batch " + (batch + 1) + " starts cleanly");
            int lastSt = st0;
            for (int t = 0; t < 600; t++) {
                // Keep both EV hatches topped up to simulate continuous 6M FE/t power supply
                ev1.stored = 64_000_000L;
                ev2.stored = 64_000_000L;
                lastSt = SpaceMultiblockEngine.tickEngine(
                    reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", tick++, store,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            check(lastSt == SpaceMultiblockEngine.STATUS_IDLE, "W4 S1 batch " + (batch + 1) + " completes at exact tick 600");
        }

        long totalFe = ev1.totalDrained + ev2.totalDrained;
        check(totalFe == 36_000_000_000L, "W4 S1: 10 batches consume exact 36,000,000,000 FE (64-bit long, no int overflow)");
        check(mana.totalExtracted == 4_800_000, "W4 S1: 10 batches consume exact 4,800,000 Mana");
        check(src.totalExtracted == 240_000, "W4 S1: 10 batches consume exact 240,000 Source");
        check(countItem(out, Items.NETHER_STAR) == 60, "W4 S1: 10 batches produce exact 60 Four-Phase Stardust stand-ins");
        check(ledger.hasOwnerRecord(teamAOwner.ownerKey()) && ledger.size() == 10,
            "W4 S1: Ledger records all 10 unique batchIds for Team A");
    }

    private static void testSuite2_W4FaultsAndConservation(HolderLookup.Provider reg, BlockPos pos) {
        // 2a: Mana extract throws AFTER taking 480,000 Mana -> deterministic rollback restores items + 24,000 Source + 480,000 Mana (or records audit lock without dup/void)
        {
            registerW4StandInRecipe();
            MemStore store = new MemStore("minecraft:overworld");
            W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            SpaceMultiblockEngine.authorizeW4Initiator(
                store, UUID.randomUUID(), "Alice", false, false, W4ProductionLedger.teamOwner(UUID.randomUUID(), "T1"), 0L
            );
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            mana.failExtractAfterTake = true;
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            int st = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(st == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && countItem(in, Items.POPPY) == 8
                && countItem(in, Items.QUARTZ) == 4
                && src.amount == 80_000
                && mana.amount == 800_000
                && ledger.size() == 0,
                "W4 S2a: Post-extract Mana fault rolls back all items, 24K Source & 480K Mana cleanly with 0 ledger records");
        }

        // 2b: Mid-batch power outage + restart + output-full hang -> ZERO ledger record until all 6 outputs physically land!
        {
            registerW4StandInRecipe();
            MemStore store = new MemStore("minecraft:overworld");
            W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            UUID alice = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(UUID.randomUUID(), "TeamPower");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);

            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(1);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(24_000, 80_000);
            MemMana mana = new MemMana(480_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            // Run 300 ticks, then cut power
            for (int t = 1; t <= 300; t++) {
                ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
                SpaceMultiblockEngine.tickEngine(
                    reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, store,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            ev1.stored = 0L; ev2.stored = 0L;
            int stPause = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 301L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(stPause == SpaceMultiblockEngine.STATUS_POWER_PAUSED && ledger.size() == 0,
                "W4 S2b-i: Mid-batch power outage pauses cleanly with 0 ledger records");

            // Simulate server restart from disk NBT, plug output slot so full output cannot insert!
            CompoundTag disk = store.tag.copy();
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore restarted = new MemStore("minecraft:overworld");
            restarted.tag = disk;
            out.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));

            int stFinal = 0;
            for (int t = 302; t <= 601; t++) {
                ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
                stFinal = SpaceMultiblockEngine.tickEngine(
                    reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, restarted,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            check(stFinal == SpaceMultiblockEngine.STATUS_OUTPUT_FULL
                && countItem(out, Items.NETHER_STAR) == 0
                && ledger.size() == 0,
                "W4 S2b-ii: Restarted batch reaching 100% with full output hatch pauses at STATUS_OUTPUT_FULL with 0 ledger records");

            // Clear output slot -> next tick delivers all 6 outputs AND writes exact 1 ledger record!
            out.setStackInSlot(0, ItemStack.EMPTY);
            int stDone = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 602L, restarted,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(stDone == SpaceMultiblockEngine.STATUS_IDLE
                && countItem(out, Items.NETHER_STAR) == 6
                && ledger.size() == 1
                && ledger.hasOwnerRecord(teamA.ownerKey()),
                "W4 S2b-iii: Clearing output hatch delivers exact 6 outputs and records ledger ONCE");
        }

        // 2c: Removal mid-batch (before 100%) drops 0 outputs, records 0 ledger entries, clears NBT & auth!
        {
            registerW4StandInRecipe();
            MemStore store = new MemStore("minecraft:overworld");
            W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            SpaceMultiblockEngine.authorizeW4Initiator(
                store, UUID.randomUUID(), "Alice", false, false, W4ProductionLedger.teamOwner(UUID.randomUUID(), "TeamBreak"), 0L
            );
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(24_000, 80_000);
            MemMana mana = new MemMana(480_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            SpaceMultiblockEngine.RemovalDrops rem = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, store, "minecraft:overworld", pos
            );
            check(!rem.settlementFailed()
                && rem.verifiedDrops().isEmpty()
                && ledger.size() == 0
                && SpaceMultiblockEngine.readW4Authorization(store.tag) == null,
                "W4 S2c: Mid-batch removal emits 0 outputs, 0 ledger records, and clears W4 auth from NBT");
        }
    }

    private static void testSuite3_W4OwnershipFullMatrix(HolderLookup.Provider reg, BlockPos pos) {
        registerW4StandInRecipe();
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        UUID charlie = UUID.randomUUID();
        UUID dave = UUID.randomUUID();
        UUID specPlayer = UUID.randomUUID();
        UUID teamAUuid = UUID.randomUUID();
        UUID teamBUuid = UUID.randomUUID();

        W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(teamAUuid, "StarSquadA");
        W4ProductionLedger.OwnerIdentity teamB = W4ProductionLedger.teamOwner(teamBUuid, "StarSquadB");
        W4ProductionLedger.OwnerIdentity soloDave = W4ProductionLedger.soloOwner(dave, "Dave");

        // Dynamic team membership map for testing team switching & leaving!
        Map<UUID, W4ProductionLedger.OwnerIdentity> currentTeams = new HashMap<>();
        currentTeams.put(alice, teamA);
        currentTeams.put(bob, teamA);
        currentTeams.put(specPlayer, teamA);
        currentTeams.put(charlie, teamB);
        currentTeams.put(dave, soloDave);
        W4ProductionLedger.TeamLookup lookup = (uuid, name, live) ->
            currentTeams.getOrDefault(uuid, W4ProductionLedger.soloOwner(uuid, name));

        MemStore store = new MemStore("minecraft:overworld");
        W4ProductionLedger.W4ProductionLedgerData ledgerSave1 = W4ProductionLedger.W4ProductionLedgerData.createForTest();
        W4ProductionLedger.W4ProductionLedgerData ledgerSave2 = W4ProductionLedger.W4ProductionLedgerData.createForTest();

        ItemStackHandler in = new ItemStackHandler(9);
        ItemStackHandler out = new ItemStackHandler(9);
        stockW4Inputs(in, 1);
        MemSource src = new MemSource(80_000, 80_000);
        MemMana mana = new MemMana(800_000, 800_000);
        MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
        MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

        // 3a: Pure automation (NO authorization) MUST NOT auto-start or guess nearest player!
        int stUnauth = SpaceMultiblockEngine.tickEngine(
            reg, null, ledgerSave1, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
            List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
        );
        check(stUnauth == SpaceMultiblockEngine.STATUS_AWAITING_AUTH
            && countItem(in, Items.POPPY) == 8 && src.amount == 80_000 && mana.amount == 800_000 && ledgerSave1.size() == 0,
            "W4 S3a: Unauthorized W4 refuses auto-start (STATUS_AWAITING_AUTH, 0 consumed, 0 ledger records)");

        // 3b: Spectator & FakePlayer strictly rejected from authorizing W4!
        boolean specAuth = SpaceMultiblockEngine.authorizeW4Initiator(store, specPlayer, "Spec", true, false, teamA, 1L);
        boolean fakeAuth = SpaceMultiblockEngine.authorizeW4Initiator(store, UUID.randomUUID(), "Fake", false, true, teamA, 1L);
        check(!specAuth && !fakeAuth && SpaceMultiblockEngine.readW4Authorization(store.tag) == null,
            "W4 S3b: Spectator and FakePlayer strictly rejected from authorizing W4");

        // 3c: Alice (in Team A) authorizes & starts batch -> then Alice SWITCHES to Team B mid-batch!
        boolean aliceAuth = SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 10L);
        check(aliceAuth, "W4 S3c-i: Non-spectator Alice authorizes W4 under Team A");

        int stStart = SpaceMultiblockEngine.tickEngine(
            reg, null, ledgerSave1, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 10L, store,
            List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
        );
        check(stStart == SpaceMultiblockEngine.STATUS_RUNNING && ledgerSave1.size() == 0,
            "W4 S3c-ii: Authorized batch starts cleanly (0 ledger records before full output delivery)");

        // Alice switches to Team B mid-batch (simulating leaving Team A or switching teams before completion!)
        currentTeams.put(alice, teamB);
        for (int t = 11; t <= 610; t++) {
            ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
            SpaceMultiblockEngine.tickEngine(
                reg, null, ledgerSave1, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
        }
        check(countItem(out, Items.NETHER_STAR) == 6 && ledgerSave1.size() == 1
            && ledgerSave1.hasOwnerRecord(teamA.ownerKey())
            && !ledgerSave1.hasOwnerRecord(teamB.ownerKey()),
            "W4 S3c-iii: Completion records strictly under frozen Team A (NOT transferred to Alice's new Team B)");

        // Idempotent repeat call for same (teamA, batchId) must stay size == 1
        W4ProductionLedger.ProductionRecord rec0 = ledgerSave1.getAllRecords().get(0);
        boolean dupAdded = W4ProductionLedger.recordCompletedBatch(
            null, ledgerSave1, rec0.ownerKey(), rec0.initiatorUuid(), rec0.initiatorTeamName(),
            rec0.dimensionId(), rec0.pos(), rec0.batchId(), 999L
        );
        check(!dupAdded && ledgerSave1.size() == 1,
            "W4 S3d: Duplicate recordCompletedBatch for same (ownerKey, batchId) is idempotent (size stays 1)");

        // Full SavedData save -> load round-trip across restart!
        CompoundTag savedTag = ledgerSave1.save(new CompoundTag(), reg);
        W4ProductionLedger.W4ProductionLedgerData reloaded = W4ProductionLedger.W4ProductionLedgerData.load(savedTag, reg);
        check(reloaded.size() == 1
            && reloaded.hasOwnerRecord(teamA.ownerKey())
            && !reloaded.hasOwnerRecord(teamB.ownerKey())
            && reloaded.getRecordsForOwner(teamA.ownerKey()).get(0).batchId().equals(rec0.batchId())
            && reloaded.getRecordsForOwner(teamA.ownerKey()).get(0).initiatorUuid().equals(alice)
            && reloaded.getRecordsForOwner(teamA.ownerKey()).get(0).pos().equals(pos),
            "W4 S3e: W4ProductionLedgerData save->load round-trip preserves exact record fields across restart");

        // Independent save isolation (ledgerSave2 has ZERO contamination from Save 1!)
        check(ledgerSave2.size() == 0 && !ledgerSave2.hasOwnerRecord(teamA.ownerKey()),
            "W4 S3f: Independent save ledgerSave2 has zero cross-save contamination from Save 1");

        // Eligibility matrix on reloaded ledger:
        // - Bob (still in Team A, even though initiator Alice left Team A!) -> TRUE
        // - Alice (switched to Team B!) -> FALSE
        // - Charlie (in Team B) -> FALSE
        // - Dave (solo, relogging or holding borrowed stardust) -> FALSE
        // - Spectator in Team A -> FALSE
        // - FakePlayer in Team A -> FALSE
        check(W4ProductionLedger.canAwardPlayer(reloaded, bob, "Bob", false, false, null, lookup),
            "W4 S3g-i: Remaining Team A member Bob earns w4_team_production even after initiator Alice left Team A");
        check(!W4ProductionLedger.canAwardPlayer(reloaded, alice, "Alice", false, false, null, lookup),
            "W4 S3g-ii: Initiator Alice who switched to Team B does NOT carry Team A record into Team B");
        check(!W4ProductionLedger.canAwardPlayer(reloaded, charlie, "Charlie", false, false, null, lookup),
            "W4 S3g-iii: Team B member Charlie does NOT receive Team A record");
        check(!W4ProductionLedger.canAwardPlayer(reloaded, dave, "Dave", false, false, null, lookup),
            "W4 S3g-iv: Unrelated solo player Dave (relogin / held stardust / Malum altar) NEVER receives record");
        check(!W4ProductionLedger.canAwardPlayer(reloaded, specPlayer, "Spec", true, false, null, lookup),
            "W4 S3g-v: Spectator in Team A is strictly denied w4_team_production");
        check(!W4ProductionLedger.canAwardPlayer(reloaded, bob, "FakeBob", false, true, null, lookup),
            "W4 S3g-vi: FakePlayer in Team A is strictly denied w4_team_production");
    }

    private static void testSuite4_RecipesAndNonBypassContracts() throws Exception {
        Path repoRoot = Path.of("").toAbsolutePath();
        // Walk up if invoked from simcreative/build
        while (repoRoot != null && !Files.exists(repoRoot.resolve("kubejs/server_scripts/m24_astral_mana_tower.js"))) {
            repoRoot = repoRoot.getParent();
        }
        check(repoRoot != null, "W4 S4: Located repo root containing m24_astral_mana_tower.js");

        String m24Server = Files.readString(repoRoot.resolve("kubejs/server_scripts/m24_astral_mana_tower.js"));
        check(m24Server.contains("malum:spirit_infusion")
            && m24Server.contains("cmnh:magic_industry/four_phase_stardust_infusion")
            && m24Server.contains("ars_nouveau:source_gem")
            && m24Server.contains("malum:refined_soulstone")
            && m24Server.contains("ars_nouveau:magebloom")
            && m24Server.contains("botania:mana_powder")
            && m24Server.contains("malum:arcane"),
            "W4 S4a: Malum spirit_infusion recipe for Four-Phase Stardust present with exact 5 inputs");

        check(m24Server.contains("oritech:assembler")
            && m24Server.contains("cmnh:magic_industry/advanced_computing_engine_stardust_boost")
            && m24Server.contains("{ item: 'oritech:advanced_computing_engine' }")
            && m24Server.contains("{ item: 'kubejs:four_phase_stardust' }")
            && m24Server.contains("{ item: 'oritech:processing_unit' }")
            && m24Server.contains("{ item: 'oritech:duratium_ingot' }")
            && m24Server.contains("count: 2, id: 'oritech:advanced_computing_engine'")
            && m24Server.contains("time: 220"),
            "W4 S4b: Oritech assembler engine boost consumes 1 original engine -> 2 engines (220t, zero first-engine bypass)");

        // Verify all 9 Authority Cards remain intact in simcreative_progression_recipes.js
        String progJs = Files.readString(repoRoot.resolve("kubejs/server_scripts/simcreative_progression_recipes.js"));
        List<String> nineCards = List.of(
            "simcreative:module_flight",
            "simcreative:module_invulnerable",
            "simcreative:module_satiety",
            "simcreative:module_instant_mine",
            "simcreative:module_armament",
            "simcreative:module_purity",
            "simcreative:module_revival",
            "simcreative:module_insight",
            "simcreative:module_voidstep"
        );
        for (String card : nineCards) {
            check(progJs.contains(card), "W4 S4c: Authority card recipe intact: " + card);
        }
    }

    private static void testSuite5_AuditRound1Fixes(HolderLookup.Provider reg, BlockPos pos) throws Exception {
        // ── P0: Direct 05.20 custom-task TeamData sync, zero carry-over across team switch, immediate join sync,
        // spectator/FakePlayer rejection, FTB Teams fail-closed (NEVER impersonate solo), & 05.20/06.12 SNBT check! ──
        {
            registerW4StandInRecipe();
            UUID alice = UUID.randomUUID();
            UUID eve = UUID.randomUUID();
            UUID spec = UUID.randomUUID();
            UUID teamAUuid = UUID.randomUUID();
            UUID teamBUuid = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(teamAUuid, "AlphaTeam");
            W4ProductionLedger.OwnerIdentity teamB = W4ProductionLedger.teamOwner(teamBUuid, "BetaTeam");

            Map<UUID, W4ProductionLedger.OwnerIdentity> membership = new HashMap<>();
            membership.put(alice, teamA);
            membership.put(spec, teamA);
            W4ProductionLedger.TeamLookup lookup = (u, n, p) -> membership.get(u);

            // Simulated FTB Quests TeamData map (teamUuid -> 05.20 progress 0L or 1L)
            Map<UUID, Long> ftbTeamData = new HashMap<>();
            W4ProductionLedger.QuestSyncSink questSink = (tid, completed) -> {
                if (completed) ftbTeamData.put(tid, 1L);
                else if (ftbTeamData.containsKey(tid)) ftbTeamData.put(tid, 0L);
            };

            W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            MemStore store = new MemStore("minecraft:overworld");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            for (int t = 0; t <= 600; t++) {
                ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
                SpaceMultiblockEngine.tickEngine(
                    reg, null, ledger, questSink, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, store,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            check(ftbTeamData.getOrDefault(teamAUuid, 0L) == 1L && ftbTeamData.getOrDefault(teamBUuid, 0L) == 0L,
                "R1 P0-a: Completing W4 sets 05.20=1L on Team A TeamData directly (Team B stays 0L)");

            // Alice leaves completed Team A and joins unrecorded Team B -> fires team-change sync & relogin sync!
            membership.put(alice, teamB);
            boolean aliceInBOnSwitch = W4ProductionLedger.syncPlayerTeamQuest(ledger, questSink, alice, "Alice", false, false, null, lookup);
            boolean aliceInBOnRelogin = W4ProductionLedger.syncPlayerTeamQuest(ledger, questSink, alice, "Alice", false, false, null, lookup);
            check(!aliceInBOnSwitch && !aliceInBOnRelogin
                && ftbTeamData.getOrDefault(teamAUuid, 0L) == 1L
                && ftbTeamData.getOrDefault(teamBUuid, 0L) == 0L,
                "R1 P0-b: Awarded Alice switching to unrecorded Team B keeps Team A=1L and Team B strictly 0L (zero steal-complete)");

            // New member Eve joins already-completed Team A -> IMMEDIATELY synced!
            ftbTeamData.remove(teamAUuid); // simulate uninitialized TeamData before Eve joins
            membership.put(eve, teamA);
            boolean eveJoinSync = W4ProductionLedger.syncPlayerTeamQuest(ledger, questSink, eve, "Eve", false, false, null, lookup);
            check(eveJoinSync && ftbTeamData.getOrDefault(teamAUuid, 0L) == 1L,
                "R1 P0-c: New member Eve joining completed Team A immediately syncs 05.20=1L on Team A TeamData");

            // Spectator & FakePlayer strictly denied sync!
            AtomicInteger sinkCalls = new AtomicInteger(0);
            W4ProductionLedger.QuestSyncSink countingSink = (tid, c) -> sinkCalls.incrementAndGet();
            boolean specSync = W4ProductionLedger.syncPlayerTeamQuest(ledger, countingSink, spec, "Spec", true, false, null, lookup);
            boolean fakeSync = W4ProductionLedger.syncPlayerTeamQuest(ledger, countingSink, eve, "FakeEve", false, true, null, lookup);
            check(!specSync && !fakeSync && sinkCalls.get() == 0,
                "R1 P0-d: Spectator & FakePlayer strictly denied 05.20 sync (0 TeamData mutations)");

            // FTB Teams loaded + lookup throws OR returns null -> MUST FAIL CLOSED (null), NEVER impersonate solo!
            W4ProductionLedger.OwnerIdentity onThrow = W4ProductionLedger.resolveOwnerWithGuard(
                true, alice, "Alice", null, (u, n, p) -> { throw new RuntimeException("simulated FTBTeams outage"); }
            );
            W4ProductionLedger.OwnerIdentity onNull = W4ProductionLedger.resolveOwnerWithGuard(
                true, alice, "Alice", null, (u, n, p) -> null
            );
            W4ProductionLedger.OwnerIdentity noFtbMod = W4ProductionLedger.resolveOwnerWithGuard(
                false, alice, "Alice", null, null
            );
            check(onThrow == null && onNull == null
                && noFtbMod != null && noFtbMod.ownerKey().equals("solo:" + alice),
                "R1 P0-e: When ftbteams is loaded, lookup errors/null strictly FAIL CLOSED (never impersonate solo); solo fallback ONLY when mod absent");

            // Verify 05.20 is type:"custom" (zero AdvancementTask!) and 06.12 keeps general_creative_crafted + depends on 05.20
            Path repoRoot = Path.of("").toAbsolutePath();
            while (repoRoot != null && !Files.exists(repoRoot.resolve("config/ftbquests/quests/chapters/05_grad_infinity.snbt"))) {
                repoRoot = repoRoot.getParent();
            }
            check(repoRoot != null, "R1 P0-f: Located quest files");
            String ch05 = Files.readString(repoRoot.resolve("config/ftbquests/quests/chapters/05_grad_infinity.snbt"));
            String ch06 = Files.readString(repoRoot.resolve("config/ftbquests/quests/chapters/06_phd_new_horizon.snbt"));
            check(ch05.contains("id: \"7105000000000201\"")
                && ch05.contains("type: \"custom\"")
                && ch05.contains("max_progress: 1L")
                && !ch05.contains("advancement: \"simcreative:quest/w4_team_production\""),
                "R1 P0-g: 05.20 uses native FTB Quests type:\"custom\" (zero AdvancementTask carry-over)");
            check(ch06.contains("advancement: \"simcreative:quest/general_creative_crafted\"")
                && ch06.contains("\"7105000000000200\""),
                "R1 P0-h: 06.12 preserves personal crafting witness general_creative_crafted and dependency on 05.20");
        }

        // ── P1-1: Tick 600 ledger unavailable -> restart & ledger recovers -> output=6, records=1, pending queue cleared,
        // ZERO duplicate outputs on restart or removal; plus removal while unavailable hands off to server-scoped retry! ──
        {
            registerW4StandInRecipe();
            UUID alice = UUID.randomUUID();
            UUID teamAUuid = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(teamAUuid, "LedgerTeam");
            MemStore store = new MemStore("minecraft:overworld");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);

            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            // Run all 601 ticks with explicitW4Ledger = null (simulating ledger unavailable at tick 600!)
            int stEnd = 0;
            for (int t = 0; t <= 600; t++) {
                ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
                stEnd = SpaceMultiblockEngine.tickEngine(
                    reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, store,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            check(stEnd == SpaceMultiblockEngine.STATUS_IDLE
                && countItem(out, Items.NETHER_STAR) == 6
                && !store.tag.contains(SpaceMultiblockEngine.NBT_JOB)
                && SpaceMultiblockEngine.readPendingLedgerCompletions(store.tag).size() == 1,
                "R1 P1-1a: Tick 600 with unavailable ledger delivers 6 outputs, clears Job, and persists 1 CmnhPendingLedgerCompletions entry");

            // Simulate restart from disk NBT -> ledger recovers on next tick!
            CompoundTag diskSnapshot = store.tag.copy();
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore restarted = new MemStore("minecraft:overworld");
            restarted.tag = diskSnapshot.copy();
            W4ProductionLedger.W4ProductionLedgerData recoveredLedger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            Map<UUID, Long> syncedMap = new HashMap<>();
            W4ProductionLedger.QuestSyncSink sink = (tid, ok) -> syncedMap.put(tid, ok ? 1L : 0L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, recoveredLedger, sink, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 601L, restarted,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(countItem(out, Items.NETHER_STAR) == 6
                && recoveredLedger.size() == 1
                && recoveredLedger.hasOwnerRecord(teamA.ownerKey())
                && syncedMap.getOrDefault(teamAUuid, 0L) == 1L
                && SpaceMultiblockEngine.readPendingLedgerCompletions(restarted.tag).isEmpty(),
                "R1 P1-1b: After restart & ledger recovery, pending completion records ONCE, syncs Team A, clears NBT queue, with ZERO duplicate outputs");

            // Subcase B: machine removed BEFORE ledger recovers -> hands off to server-scoped PENDING_FAILED_LEDGER_COMPLETIONS, 0 drops, retry records ONCE!
            final Object srvScope = new Object();
            MemStore removedBeforeRecovery = new MemStore("minecraft:overworld");
            removedBeforeRecovery.tag = diskSnapshot.copy();
            SpaceMultiblockEngine.RemovalDrops remDrops = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, null, srvScope, removedBeforeRecovery, "minecraft:overworld", pos
            );
            W4ProductionLedger.W4ProductionLedgerData ledgerAfterBreak = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            int flushed = SpaceMultiblockEngine.retryPendingFailedLedgerCompletions(srvScope, ledgerAfterBreak, sink);
            check(remDrops.verifiedDrops().isEmpty()
                && flushed == 1
                && ledgerAfterBreak.size() == 1
                && SpaceMultiblockEngine.getPendingFailedLedgerCountForScope(srvScope) == 0,
                "R1 P1-1c: Removal while ledger unavailable hands off to server-scoped retry queue (0 duplicate drops, retry records exact 1)");
        }

        // ── P1-2: Working tick 1 allows PendingFeTick WAL, write #2+ refuses FE commit & fault lock, next tick recovers ->
        // FePaid == 6,000,000, STATUS_LOCK_BROKEN, AND CmnhSpaceJob retains exact frozen InitiatorUuid/OwnerKey/InitiatorTeamName
        // EVEN IF root CmnhW4Auth was re-authorized to Team B! ──
        {
            registerW4StandInRecipe();
            UUID alice = UUID.randomUUID();
            UUID bob = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(UUID.randomUUID(), "FrozenOriginA");
            W4ProductionLedger.OwnerIdentity teamB = W4ProductionLedger.teamOwner(UUID.randomUUID(), "NewAuthTeamB");

            MemStore store = new MemStore("minecraft:overworld");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);

            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            // Tick 0 starts batch cleanly under Team A
            int st0 = SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(st0 == SpaceMultiblockEngine.STATUS_RUNNING, "R1 P1-2a: W4 batch starts cleanly under Team A");

            // Re-authorize root CmnhW4Auth to Team B while Team A's batch is running (must NOT hijack active Job!)
            SpaceMultiblockEngine.authorizeW4Initiator(store, bob, "Bob", false, false, teamB, 1L);

            // Working tick 1: allow write #1 (PendingFeTick WAL), refuse write #2+ (FE commit + fault lock write!)
            AtomicInteger wCnt = new AtomicInteger(0);
            store.onBeforeWrite = () -> { if (wCnt.incrementAndGet() >= 2) throw new RuntimeException("post-PendingFeTick outage"); };
            int st1 = SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 1L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            check(st1 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN, "R1 P1-2b: Post-PendingFeTick write outage halts fail-closed");

            // Recover storage on tick 2 -> tryFlushFaultJournal writes back copied ActiveJob!
            store.onBeforeWrite = null;
            int st2 = SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 2L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            CompoundTag jobTag = store.tag.getCompound(SpaceMultiblockEngine.NBT_JOB);
            check(st2 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && jobTag.getLong("FePaid") == 6_000_000L
                && jobTag.getString("InitiatorUuid").equals(alice.toString())
                && jobTag.getString("OwnerKey").equals(teamA.ownerKey())
                && jobTag.getString("InitiatorTeamName").equals("FrozenOriginA"),
                "R1 P1-2c: copyActiveJob + fault journal flush preserves exact FePaid=6M & frozen Team A triplet (never hijacked by root Team B auth)");
        }

        // ── P2-1: STATUS_OUTPUT_FULL with 600/600 undelivered -> displayProgressPercent()==99 & displayProgressRatio()==0.99f! ──
        {
            registerW4StandInRecipe();
            UUID alice = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(UUID.randomUUID(), "CapTeam");
            MemStore store = new MemStore("minecraft:overworld");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);

            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(1);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            // Start batch, then plug output slot before tick 600!
            SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            out.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            for (int t = 1; t <= 600; t++) {
                ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
                SpaceMultiblockEngine.tickEngine(
                    reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, store,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            SpaceMultiblockEngine.CollectedParts parts = new SpaceMultiblockEngine.CollectedParts(
                new Object(), new Object(), List.of(), List.of(), true,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2)
            );
            SpaceMultiblockEngine.SpaceMachineStatus status = SpaceMultiblockEngine.computeStatus(
                reg, new SpaceMultiblockEngine.MachineKey("minecraft:overworld", pos), null, store, parts
            );
            check(status.statusCode() == SpaceMultiblockEngine.STATUS_OUTPUT_FULL
                && status.progressTicks() == 600 && status.durationTicks() == 600
                && status.displayProgressPercent() == 99
                && Math.abs(status.displayProgressRatio() - 0.99f) < 1e-6f,
                "R1 P2-1: STATUS_OUTPUT_FULL at 600/600 strictly caps displayProgressPercent=99 and displayProgressRatio=0.99f (never 100%/1.0)");
        }
    }

    private static void testSuite6_AuditRound2RealFtbAndDurability(HolderLookup.Provider reg, BlockPos pos) {
        // ── P0 (0.16.2): Real ftb-quests TeamData / Quest / CustomTask proof for copyData, mergeData, legacy save,
        // deferred offline team switch, zero collateral damage to other quests, & SNBT serialize/deserialize reload! ──
        {
            class LocalQuestFile extends BaseQuestFile {
                @Override public boolean isServerSide() { return false; }
                @Override public HolderLookup.Provider holderLookup() { return reg; }
                @Override public String getLocale() { return "en_us"; }
                @Override public boolean isPlayerOnTeam(net.minecraft.world.entity.player.Player player, TeamData teamData) { return false; }
                @Override public boolean deleteObjects(java.util.List<Long> ids) { return false; }
                @Override public dev.architectury.utils.Env getSide() { return dev.architectury.utils.Env.CLIENT; }
                void refresh() { refreshIDMap(); }
            }
            LocalQuestFile qFile = new LocalQuestFile();
            Chapter ch = new Chapter(0x7105000000000001L, qFile, qFile.getDefaultChapterGroup());
            qFile.getDefaultChapterGroup().addChapter(ch);
            ch.onCreated();

            Quest q0520 = new Quest(W4ProductionLedger.QUEST_ID_05_20, ch);
            q0520.onCreated();
            CustomTask t0520 = new CustomTask(W4ProductionLedger.TASK_ID_05_20, q0520);
            t0520.setMaxProgress(1L);
            t0520.onCreated();

            Quest qDownstream = new Quest(0x35A91401AF8C8B41L, ch);
            qDownstream.addDependency(q0520);
            qDownstream.onCreated();

            Quest qOther = new Quest(0x7105000000000099L, ch);
            qOther.onCreated();
            CustomTask tOther = new CustomTask(0x710500000000009AL, qOther);
            tOther.setMaxProgress(1L);
            tOther.onCreated();

            qFile.refresh();

            UUID soloUuid = UUID.randomUUID();
            UUID teamCopyUuid = UUID.randomUUID();
            UUID teamMergeUuid = UUID.randomUUID();
            UUID teamLegacyUuid = UUID.randomUUID();

            // Solo player completes BOTH 05.20 AND unrelated qOther
            TeamData tdSolo = new TeamData(soloUuid, qFile, "SoloAlice");
            tdSolo.setProgress(t0520, 1L);
            tdSolo.setCompleted(q0520.id, new Date(1_700_000_000_000L));
            tdSolo.setProgress(tOther, 1L);
            tdSolo.setCompleted(qOther.id, new Date(1_700_000_000_000L));
            check(tdSolo.isCompleted(q0520) && tdSolo.areDependenciesComplete(qDownstream) && tdSolo.isCompleted(qOther),
                "R2 P0-a: Real FTB TeamData solo baseline has 05.20, downstream dep, and unrelated qOther completed");

            // Path 1: Real copyData into unrecorded new team -> reproduces inherited parent completion, then reconcileTeamData clears it!
            TeamData tdCopy = new TeamData(teamCopyUuid, qFile, "UnrecordedCopyTeam");
            tdCopy.copyData(tdSolo);
            check(tdCopy.isCompleted(q0520) && tdCopy.areDependenciesComplete(qDownstream),
                "R2 P0-b1: Confirmed real FTB copyData leaks parent 05.20 completion before reconciliation");
            W4FtbBridge.reconcileTeamData(tdCopy, q0520, t0520, false);
            check(tdCopy.getProgress(t0520) == 0L
                && !tdCopy.isCompleted(t0520)
                && !tdCopy.isCompleted(q0520)
                && tdCopy.getRelativeProgress(q0520) == 0
                && !tdCopy.areDependenciesComplete(qDownstream)
                && tdCopy.isCompleted(qOther),
                "R2 P0-b2: After reconcileTeamData on copyData team: task=0, questCompleted=false, relative=0, downstream=false, qOther untouched");

            SNBTCompoundTag copySnbt = tdCopy.serializeNBT();
            TeamData tdCopyReloaded = new TeamData(teamCopyUuid, qFile, "UnrecordedCopyTeam");
            tdCopyReloaded.deserializeNBT(copySnbt);
            check(tdCopyReloaded.getProgress(t0520) == 0L
                && !tdCopyReloaded.isCompleted(t0520)
                && !tdCopyReloaded.isCompleted(q0520)
                && tdCopyReloaded.getRelativeProgress(q0520) == 0
                && !tdCopyReloaded.areDependenciesComplete(qDownstream)
                && tdCopyReloaded.isCompleted(qOther),
                "R2 P0-b3: After serializeNBT -> deserializeNBT reload on copyData team: 05.20 & downstream remain false, qOther stays true");

            // Path 2: Real mergeData into unrecorded team -> reconcileTeamData clears parent + child + downstream while keeping qOther!
            TeamData tdMerge = new TeamData(teamMergeUuid, qFile, "UnrecordedMergeTeam");
            tdMerge.mergeData(tdSolo);
            W4FtbBridge.reconcileTeamData(tdMerge, q0520, t0520, false);
            SNBTCompoundTag mergeSnbt = tdMerge.serializeNBT();
            TeamData tdMergeReloaded = new TeamData(teamMergeUuid, qFile, "UnrecordedMergeTeam");
            tdMergeReloaded.deserializeNBT(mergeSnbt);
            check(tdMergeReloaded.getProgress(t0520) == 0L
                && !tdMergeReloaded.isCompleted(t0520)
                && !tdMergeReloaded.isCompleted(q0520)
                && tdMergeReloaded.getRelativeProgress(q0520) == 0
                && !tdMergeReloaded.areDependenciesComplete(qDownstream)
                && tdMergeReloaded.isCompleted(qOther),
                "R2 P0-c: Real mergeData + reconcileTeamData + NBT reload keeps 05.20/downstream=false and qOther=true");

            // Path 3: Legacy save with child task progress ALREADY 0L, but stale parent completed={0x7105000000000200L: ts}!
            TeamData tdLegacy = new TeamData(teamLegacyUuid, qFile, "LegacyStaleParent");
            tdLegacy.setCompleted(q0520.id, new Date(1_700_000_000_000L));
            tdLegacy.setProgress(tOther, 1L);
            tdLegacy.setCompleted(qOther.id, new Date(1_700_000_000_000L));
            check(tdLegacy.getProgress(t0520) == 0L && tdLegacy.isCompleted(q0520),
                "R2 P0-d1: Legacy save reproduces taskProgress=0 with stale parent completed=true");
            W4FtbBridge.reconcileTeamData(tdLegacy, q0520, t0520, false);
            check(!tdLegacy.isCompleted(q0520)
                && !tdLegacy.areDependenciesComplete(qDownstream)
                && tdLegacy.isCompleted(qOther),
                "R2 P0-d2: reconcileTeamData does NOT skip when child==0; clears stale parent completed & downstream while preserving qOther");

            // Path 4: Deferred next-tick queue (covers offline team switch AFTER copyData): unrecorded team cleared, recorded solo kept!
            final Object srvScope = new Object();
            TeamData tdOfflineNew = new TeamData(UUID.randomUUID(), qFile, "OfflineSwitchedTeam");
            tdOfflineNew.copyData(tdSolo);
            W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            ledger.recordOnce(new W4ProductionLedger.ProductionRecord(
                "solo:" + soloUuid, soloUuid, "SoloAlice", "minecraft:overworld", pos, "batch-solo-1", 100L
            ));
            Map<UUID, TeamData> liveDataMap = new HashMap<>();
            liveDataMap.put(soloUuid, tdSolo);
            liveDataMap.put(tdOfflineNew.getTeamId(), tdOfflineNew);
            W4ProductionLedger.QuestSyncSink realSink = (tid, completed) -> {
                TeamData td = liveDataMap.get(tid);
                if (td != null) W4FtbBridge.reconcileTeamData(td, q0520, t0520, completed);
            };
            W4ProductionLedger.enqueueDeferredTeamSync(srvScope, tdOfflineNew.getTeamId());
            W4ProductionLedger.enqueueDeferredTeamSync(srvScope, soloUuid);
            int drained = W4ProductionLedger.drainDeferredTeamSync(srvScope, ledger, realSink);
            check(drained == 2
                && W4ProductionLedger.getDeferredTeamSyncCountForScope(srvScope) == 0
                && !tdOfflineNew.isCompleted(q0520) && !tdOfflineNew.areDependenciesComplete(qDownstream)
                && tdSolo.isCompleted(q0520) && tdSolo.areDependenciesComplete(qDownstream),
                "R2 P0-e: Deferred post-copyData queue reconciles offline switch cleanly (unrecorded cleared, recorded preserved)");
        }

        // ── P1 (0.16.2): Break tower while ledger unavailable -> durable handoff to SpaceRemovalReceiptData BEFORE clearing BE:
        // (1) Survives 250+ failed retry ticks (NEVER dropped at 200!);
        // (2) Survives server stop + SpaceRemovalReceiptData.save/load reload + duplicate callback idempotency! ──
        {
            registerW4StandInRecipe();
            UUID alice = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(UUID.randomUUID(), "DurableTeam");
            MemStore store = new MemStore("minecraft:overworld");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);

            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            for (int t = 0; t <= 600; t++) {
                ev1.stored = 64_000_000L; ev2.stored = 64_000_000L;
                SpaceMultiblockEngine.tickEngine(
                    reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", t, store,
                    List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
                );
            }
            CompoundTag pendingBeDisk = store.tag.copy();
            check(countItem(out, Items.NETHER_STAR) == 6
                && SpaceMultiblockEngine.readPendingLedgerCompletions(pendingBeDisk).size() == 1,
                "R2 P1-a: Completed batch with unavailable ledger leaves 6 outputs & 1 BE pending completion");

            // Subcase 1: Break tower while ledger unavailable, fail 250 consecutive ticks -> MUST NOT drop at 200 -> recovers cleanly!
            final Object srv1 = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts1 = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            MemStore breakStore1 = new MemStore("minecraft:overworld");
            breakStore1.tag = pendingBeDisk.copy();
            SpaceMultiblockEngine.RemovalDrops d1 = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts1, srv1, breakStore1, "minecraft:overworld", pos
            );
            check(d1.verifiedDrops().isEmpty()
                && receipts1.getPendingLedgerCount() == 1
                && SpaceMultiblockEngine.getPendingFailedLedgerCountForScope(srv1) == 1,
                "R2 P1-b1: Tower break durably hands off pending completion to SpaceRemovalReceiptData before clearing BE");
            for (int retryTick = 0; retryTick < 250; retryTick++) {
                SpaceMultiblockEngine.retryPendingFailedLedgerCompletions(srv1, null, null);
            }
            check(SpaceMultiblockEngine.getPendingFailedLedgerCountForScope(srv1) == 1
                && receipts1.getPendingLedgerCount() == 1,
                "R2 P1-b2: After 250 failed retry ticks, pending ledger completion is NEVER dropped");
            W4ProductionLedger.W4ProductionLedgerData ledger1 = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            int flushed1 = SpaceMultiblockEngine.retryPendingFailedLedgerCompletions(srv1, ledger1, null);
            check(flushed1 == 1 && ledger1.size() == 1 && ledger1.hasOwnerRecord(teamA.ownerKey())
                && SpaceMultiblockEngine.getPendingFailedLedgerCountForScope(srv1) == 0
                && receipts1.getPendingLedgerCount() == 0,
                "R2 P1-b3: Recovery after 250+ ticks records exact 1 ledger entry and clears both memory & SavedData");

            // Subcase 2: Break tower -> server stop evicts memory -> SpaceRemovalReceiptData.save/load reload -> flush recovers exact 1, repeat is idempotent 0!
            final Object srv2 = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts2 = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            MemStore breakStore2 = new MemStore("minecraft:overworld");
            breakStore2.tag = pendingBeDisk.copy();
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts2, srv2, breakStore2, "minecraft:overworld", pos);
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForServer(srv2);
            check(SpaceMultiblockEngine.getPendingFailedLedgerCountForScope(srv2) == 0
                && receipts2.getPendingLedgerCount() == 1,
                "R2 P1-c1: Server stop frees in-memory refs while preserving SpaceRemovalReceiptData.PendingLedgerCompletions");

            CompoundTag savedR2 = receipts2.save(new CompoundTag(), reg);
            SpaceMultiblockEngine.SpaceRemovalReceiptData reloadedR2 = SpaceMultiblockEngine.SpaceRemovalReceiptData.load(savedR2, reg);
            W4ProductionLedger.W4ProductionLedgerData ledger2 = W4ProductionLedger.W4ProductionLedgerData.createForTest();
            int fA = SpaceMultiblockEngine.flushPersistedPendingLedgerCompletions(null, reloadedR2, ledger2, null);
            int fB = SpaceMultiblockEngine.flushPersistedPendingLedgerCompletions(null, reloadedR2, ledger2, null);
            check(fA == 1 && fB == 0 && ledger2.size() == 1 && reloadedR2.getPendingLedgerCount() == 0
                && countItem(out, Items.NETHER_STAR) == 6,
                "R2 P1-c2: Reloaded SpaceRemovalReceiptData flushes exact 1 record idempotently (0 duplicate outputs)");
        }

        // ── P2 (0.16.2): Explicit computeStatus assertion when locked after A started, B re-authorized root, & PendingFeTick fault! ──
        {
            registerW4StandInRecipe();
            UUID alice = UUID.randomUUID();
            UUID bob = UUID.randomUUID();
            W4ProductionLedger.OwnerIdentity teamA = W4ProductionLedger.teamOwner(UUID.randomUUID(), "FrozenOriginA");
            W4ProductionLedger.OwnerIdentity teamB = W4ProductionLedger.teamOwner(UUID.randomUUID(), "NewAuthTeamB");

            MemStore store = new MemStore("minecraft:overworld");
            SpaceMultiblockEngine.authorizeW4Initiator(store, alice, "Alice", false, false, teamA, 0L);

            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler out = new ItemStackHandler(9);
            stockW4Inputs(in, 1);
            MemSource src = new MemSource(80_000, 80_000);
            MemMana mana = new MemMana(800_000, 800_000);
            MemEnergy ev1 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);
            MemEnergy ev2 = new MemEnergy(64_000_000L, 64_000_000L, 4_194_304L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 0L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            SpaceMultiblockEngine.authorizeW4Initiator(store, bob, "Bob", false, false, teamB, 1L);

            AtomicInteger wCnt = new AtomicInteger(0);
            store.onBeforeWrite = () -> { if (wCnt.incrementAndGet() >= 2) throw new RuntimeException("post-PendingFeTick outage"); };
            SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 1L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );
            store.onBeforeWrite = null;
            SpaceMultiblockEngine.tickEngine(
                reg, null, null, null, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld", 2L, store,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2), false
            );

            SpaceMultiblockEngine.CollectedParts parts = new SpaceMultiblockEngine.CollectedParts(
                new Object(), new Object(), List.of(), List.of(), true,
                List.of(in), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(ev1, ev2)
            );
            SpaceMultiblockEngine.SpaceMachineStatus lockedStatus = SpaceMultiblockEngine.computeStatus(
                reg, new SpaceMultiblockEngine.MachineKey("minecraft:overworld", pos), null, store, parts
            );
            check(lockedStatus.statusCode() == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && lockedStatus.authOwnerKey().equals(teamA.ownerKey())
                && lockedStatus.authOwnerName().equals("FrozenOriginA"),
                "R2 P2: Locked computeStatus displays frozen historical job owner FrozenOriginA (NEVER overwritten by root NewAuthTeamB)");
        }
    }

    private static void testSuite7_AuditRound3ServerSideFtbGraphAndPrereqs(HolderLookup.Provider reg) {
        // Real server-side BaseQuestFile (isServerSide = true) + real TeamData / Quest / CustomTask /
        // AdvancementTask / ItemTask / XPReward(150) mirroring actual 03.11 -> 05.20 -> 06.12 (+ 6 deps) -> 07.1 + qOther!
        class ServerTestQuestFile extends BaseQuestFile {
            @Override public boolean isServerSide() { return true; }
            @Override public HolderLookup.Provider holderLookup() { return reg; }
            @Override public String getLocale() { return "en_us"; }
            @Override public boolean isPlayerOnTeam(net.minecraft.world.entity.player.Player player, TeamData teamData) { return false; }
            @Override public boolean deleteObjects(List<Long> ids) { return false; }
            @Override public dev.architectury.utils.Env getSide() { return dev.architectury.utils.Env.SERVER; }
            void refresh() { refreshIDMap(); }
        }

        ServerTestQuestFile qFile = new ServerTestQuestFile();
        CompoundTag flexTag = new CompoundTag();
        flexTag.putString("progression_mode", "flexible");

        Chapter ch03 = new Chapter(0x7103000000000001L, qFile, qFile.getDefaultChapterGroup());
        qFile.getDefaultChapterGroup().addChapter(ch03);
        ch03.onCreated();
        Chapter ch05 = new Chapter(0x7105000000000001L, qFile, qFile.getDefaultChapterGroup());
        ch05.readData(flexTag, reg);
        qFile.getDefaultChapterGroup().addChapter(ch05);
        ch05.onCreated();
        Chapter ch06 = new Chapter(0x7106000000000001L, qFile, qFile.getDefaultChapterGroup());
        ch06.readData(flexTag, reg);
        qFile.getDefaultChapterGroup().addChapter(ch06);
        ch06.onCreated();
        Chapter ch07 = new Chapter(0x7D10000000000001L, qFile, qFile.getDefaultChapterGroup());
        ch07.readData(flexTag, reg);
        qFile.getDefaultChapterGroup().addChapter(ch07);
        ch07.onCreated();

        // 03.11 (2CDD5AB817032A34)
        Quest q0311 = new Quest(0x2CDD5AB817032A34L, ch03);
        q0311.onCreated();
        CustomTask t0311 = new CustomTask(0x2CDD5AB817032A35L, q0311);
        t0311.setMaxProgress(1L);
        t0311.onCreated();

        // 05.20 (7105000000000200) depends on 03.11, has CustomTask + XPReward(150)
        Quest q0520 = new Quest(W4ProductionLedger.QUEST_ID_05_20, ch05);
        q0520.addDependency(q0311);
        q0520.onCreated();
        CustomTask t0520 = new CustomTask(W4ProductionLedger.TASK_ID_05_20, q0520);
        t0520.setMaxProgress(1L);
        t0520.onCreated();
        XPReward r0520 = new XPReward(0x7105000000000202L, q0520, 150);
        r0520.onCreated();

        // 6 other real dependencies of 06.12 from 06_phd_new_horizon.snbt
        long[] siblingIds = new long[] {
            0x37459720F4E820D6L,
            0x1D6BAE3787F38C06L,
            0x6F63884610ABB13BL,
            0x3EAFE502B895E910L,
            0x09F310D160E7D041L,
            0x7106000000000010L
        };
        Quest[] siblings = new Quest[siblingIds.length];
        CustomTask[] siblingTasks = new CustomTask[siblingIds.length];
        for (int i = 0; i < siblingIds.length; i++) {
            siblings[i] = new Quest(siblingIds[i], ch06);
            siblings[i].onCreated();
            siblingTasks[i] = new CustomTask(siblingIds[i] + 1L, siblings[i]);
            siblingTasks[i].setMaxProgress(1L);
            siblingTasks[i].onCreated();
        }

        // 06.12 (35A91401AF8C8B41) depends on 05.20 + all 6 siblings, has AdvancementTask + XPReward(200)
        Quest q0612 = new Quest(0x35A91401AF8C8B41L, ch06);
        for (Quest sib : siblings) q0612.addDependency(sib);
        q0612.addDependency(q0520);
        q0612.onCreated();
        AdvancementTask t0612 = new AdvancementTask(0x0559137A92607E75L, q0612);
        t0612.onCreated();
        XPReward r0612 = new XPReward(0x112DF738F0E54779L, q0612, 200);
        r0612.onCreated();

        // 07.1 (7D10000000000002) depends on 06.12, has ItemTask (postdoc certificate)
        Quest q071 = new Quest(0x7D10000000000002L, ch07);
        q071.addDependency(q0612);
        q071.onCreated();
        ItemTask t071 = new ItemTask(0x7D10000000000003L, q071);
        t071.setStackAndCount(new ItemStack(Items.NETHER_STAR), 1);
        t071.onCreated();

        // Unrelated quest qOther
        Quest qOther = new Quest(0x7105000000000099L, ch05);
        qOther.onCreated();
        CustomTask tOther = new CustomTask(0x710500000000009AL, qOther);
        tOther.setMaxProgress(1L);
        tOther.onCreated();

        qFile.refresh();

        class OfflineServerTeamData extends TeamData {
            OfflineServerTeamData(UUID id, BaseQuestFile f, String name) { super(id, f, name); }
            @Override public java.util.Collection<net.minecraft.server.level.ServerPlayer> getOnlineMembers() {
                return List.of();
            }
        }

        UUID alicePlayerUuid = UUID.randomUUID();
        UUID soloTeamUuid = UUID.randomUUID();
        Date t0 = new Date(1_700_000_000_000L);

        // Solo Alice completed 03.11, all 6 siblings, 05.20 (reward claimed), 06.12 (reward claimed), qOther; NOT 07.1
        TeamData tdSolo = new OfflineServerTeamData(soloTeamUuid, qFile, "SoloAlice");
        tdSolo.setProgress(t0311, 1L);
        for (CustomTask st : siblingTasks) tdSolo.setProgress(st, 1L);
        tdSolo.setProgress(t0520, 1L);
        tdSolo.markRewardAsClaimed(alicePlayerUuid, r0520, t0.getTime());
        tdSolo.setProgress(t0612, 1L);
        tdSolo.markRewardAsClaimed(alicePlayerUuid, r0612, t0.getTime());
        tdSolo.setProgress(tOther, 1L);

        check(tdSolo.isCompleted(q0311)
            && tdSolo.isCompleted(q0520)
            && tdSolo.isCompleted(q0612)
            && !tdSolo.isCompleted(q071)
            && tdSolo.areDependenciesComplete(q071)
            && tdSolo.isCompleted(qOther)
            && tdSolo.getClaimType(alicePlayerUuid, r0520) == RewardClaimType.CLAIMED
            && tdSolo.getClaimType(alicePlayerUuid, r0612) == RewardClaimType.CLAIMED,
            "R3 Baseline: Server-side solo TeamData has 03.11, 05.20(claimed), 06.12(claimed), qOther completed & 07.1 unlocked");

        // ── R3 P0-a: copyData -> reconcileTeamData(false) -> reload -> cert task setProgress(1) MUST NOT complete 07.1! ──
        UUID copyTeamUuid = UUID.randomUUID();
        TeamData tdCopy = new OfflineServerTeamData(copyTeamUuid, qFile, "UnrecordedCopyTeam");
        tdCopy.copyData(tdSolo);
        W4FtbBridge.reconcileTeamData(tdCopy, q0520, t0520, false);

        SNBTCompoundTag copySnbt = tdCopy.serializeNBT();
        TeamData tdCopyReloaded = new OfflineServerTeamData(copyTeamUuid, qFile, "UnrecordedCopyTeam");
        tdCopyReloaded.deserializeNBT(copySnbt);
        check(!tdCopyReloaded.isCompleted(q0520)
            && tdCopyReloaded.getProgress(t0520) == 0L
            && !tdCopyReloaded.areDependenciesComplete(q0612)
            && !tdCopyReloaded.isCompleted(q0612)
            && tdCopyReloaded.getProgress(t0612) == 1L
            && tdCopyReloaded.isRewardClaimed(alicePlayerUuid, r0520)
            && tdCopyReloaded.isRewardClaimed(alicePlayerUuid, r0612)
            && !tdCopyReloaded.areDependenciesComplete(q071)
            && tdCopyReloaded.isCompleted(qOther),
            "R3 P0-a1: copyData + reconcile(false) + reload clears 05.20 & 06.12 parent, keeps t0612=1 & claimed rewards & qOther, locks 07.1 deps");

        tdCopyReloaded.setProgress(t071, 1L);
        check(!tdCopyReloaded.isCompleted(q071) && tdCopyReloaded.getProgress(t071) == 1L,
            "R3 P0-a2: Even with cert progress=1, 07.1 stays FALSE while 05.20/06.12 are uncompleted");

        // ── R3 P0-b: mergeData -> reconcileTeamData(false) -> reload -> cert task setProgress(1) MUST NOT complete 07.1! ──
        UUID mergeTeamUuid = UUID.randomUUID();
        TeamData tdMerge = new OfflineServerTeamData(mergeTeamUuid, qFile, "UnrecordedMergeTeam");
        tdMerge.mergeData(tdSolo);
        W4FtbBridge.reconcileTeamData(tdMerge, q0520, t0520, false);

        SNBTCompoundTag mergeSnbt = tdMerge.serializeNBT();
        TeamData tdMergeReloaded = new OfflineServerTeamData(mergeTeamUuid, qFile, "UnrecordedMergeTeam");
        tdMergeReloaded.deserializeNBT(mergeSnbt);
        tdMergeReloaded.setProgress(t071, 1L);
        check(!tdMergeReloaded.isCompleted(q0520)
            && !tdMergeReloaded.areDependenciesComplete(q0612)
            && !tdMergeReloaded.isCompleted(q0612)
            && tdMergeReloaded.getProgress(t0612) == 1L
            && tdMergeReloaded.isRewardClaimed(alicePlayerUuid, r0520)
            && tdMergeReloaded.isRewardClaimed(alicePlayerUuid, r0612)
            && !tdMergeReloaded.areDependenciesComplete(q071)
            && !tdMergeReloaded.isCompleted(q071)
            && tdMergeReloaded.isCompleted(qOther),
            "R3 P0-b: mergeData + reconcile(false) + reload blocks 06.12 & 07.1 even with cert=1 while preserving t0612=1, claimed rewards & qOther");

        // ── R3 P0-c: Legacy save where 05.20 is ALREADY clean, but 06.12 still has stale parent completed ──
        TeamData tdLegacy = new OfflineServerTeamData(UUID.randomUUID(), qFile, "LegacyDirtyDownstreamTeam");
        tdLegacy.setProgress(t0311, 1L);
        for (CustomTask st : siblingTasks) tdLegacy.setProgress(st, 1L);
        tdLegacy.setProgress(t0612, 1L);
        tdLegacy.setCompleted(q0612.id, t0); // stale leaked 06.12 parent completion while 05.20 is already clean
        tdLegacy.setProgress(tOther, 1L);
        check(!tdLegacy.isCompleted(q0520) && tdLegacy.getProgress(t0520) == 0L && tdLegacy.isCompleted(q0612) && tdLegacy.areDependenciesComplete(q071),
            "R3 P0-c1: Legacy save reproduced with clean 05.20 but stale completed 06.12 unlocking 07.1");
        W4FtbBridge.reconcileTeamData(tdLegacy, q0520, t0520, false);
        check(!tdLegacy.isCompleted(q0612)
            && tdLegacy.getProgress(t0612) == 1L
            && !tdLegacy.areDependenciesComplete(q071)
            && tdLegacy.isCompleted(qOther),
            "R3 P0-c2: reconcile(false) STILL walks downstream even when 05.20 was already clean, clearing 06.12 parent & locking 07.1");

        // ── R3 P0-d: After real W4 production, reconcileTeamData(true) recovers 05.20 -> 06.12 -> 07.1 without double rewards! ──
        W4FtbBridge.reconcileTeamData(tdCopyReloaded, q0520, t0520, true);
        check(tdCopyReloaded.isCompleted(q0520)
            && tdCopyReloaded.isCompleted(q0612)
            && tdCopyReloaded.isCompleted(q071)
            && tdCopyReloaded.getClaimType(alicePlayerUuid, r0520) == RewardClaimType.CLAIMED
            && tdCopyReloaded.getClaimType(alicePlayerUuid, r0612) == RewardClaimType.CLAIMED
            && !tdCopyReloaded.getClaimType(alicePlayerUuid, r0520).canClaim()
            && !tdCopyReloaded.getClaimType(alicePlayerUuid, r0612).canClaim(),
            "R3 P0-d: Real W4 production + reconcile(true) naturally recovers 05.20 -> 06.12 -> 07.1 while preserving CLAIMED reward flags (!canClaim)");

        // ── R3 P1-a: Early W4 production while 03.11 == false (fresh team) MUST NOT complete 05.20 or unlock 150 XP! ──
        UUID earlyPlayerUuid = UUID.randomUUID();
        TeamData tdEarlyFresh = new OfflineServerTeamData(UUID.randomUUID(), qFile, "EarlyFreshTeam");
        W4FtbBridge.reconcileTeamData(tdEarlyFresh, q0520, t0520, true);
        check(tdEarlyFresh.getProgress(t0520) == 1L
            && !tdEarlyFresh.areDependenciesComplete(q0520)
            && !tdEarlyFresh.isCompleted(q0520)
            && tdEarlyFresh.getClaimType(earlyPlayerUuid, r0520) == RewardClaimType.CANT_CLAIM,
            "R3 P1-a1: Fresh team with 03.11=false keeps t0520=1, 05.20=false, XPReward(150)=CANT_CLAIM");
        // Now complete 03.11 -> 05.20 natively auto-completes and XPReward(150) becomes CAN_CLAIM!
        tdEarlyFresh.setProgress(t0311, 1L);
        check(tdEarlyFresh.areDependenciesComplete(q0520)
            && tdEarlyFresh.isCompleted(q0520)
            && tdEarlyFresh.getClaimType(earlyPlayerUuid, r0520) == RewardClaimType.CAN_CLAIM,
            "R3 P1-a2: Completing 03.11 natively auto-completes 05.20 and flips XPReward(150) to CAN_CLAIM");

        // ── R3 P1-b: Pre-existing task=1 team + dirty legacy 05.20 timestamp while 03.11 == false! ──
        TeamData tdEarlyExisting = new OfflineServerTeamData(UUID.randomUUID(), qFile, "EarlyExistingDirtyTeam");
        tdEarlyExisting.setProgress(t0520, 1L);
        tdEarlyExisting.setCompleted(q0520.id, t0); // dirty timestamp from old save / old version
        W4FtbBridge.reconcileTeamData(tdEarlyExisting, q0520, t0520, true);
        check(tdEarlyExisting.getProgress(t0520) == 1L
            && !tdEarlyExisting.areDependenciesComplete(q0520)
            && !tdEarlyExisting.isCompleted(q0520)
            && tdEarlyExisting.getClaimType(earlyPlayerUuid, r0520) == RewardClaimType.CANT_CLAIM,
            "R3 P1-b1: Existing task=1 + dirty legacy 05.20 timestamp while 03.11=false is stripped to 05.20=false & CANT_CLAIM");
        tdEarlyExisting.setProgress(t0311, 1L);
        check(tdEarlyExisting.areDependenciesComplete(q0520)
            && tdEarlyExisting.isCompleted(q0520)
            && tdEarlyExisting.getClaimType(earlyPlayerUuid, r0520) == RewardClaimType.CAN_CLAIM,
            "R3 P1-b2: Once 03.11 completes, existing team's 05.20 natively becomes true and XPReward(150) becomes CAN_CLAIM");
    }

    private static void testSuite8_W4MultiRecipeCoexistence(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearRuntimeDiagnostics();
        SpaceMultiblockEngine.clearRecipes(SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER.toString());
        SpaceMultiblockEngine.registerAuthorizedFactoryRecipe(
            "cmnh:factory/w4/stardust",
            SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER.toString(),
            null,
            List.of("minecraft:amethyst_shard|4"),
            List.of(),
            List.of(),
            2000,
            40000,
            List.of("minecraft:nether_star|6"),
            1_000_000L,
            5,
            false,
            null,
            5
        );
        SpaceMultiblockEngine.registerFactoryRecipe(
            "cmnh:factory/w4/bulk_sample_test",
            SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER.toString(),
            null,
            List.of("minecraft:gold_ingot|4"),
            List.of("minecraft:diamond|1"),
            List.of(),
            1000,
            20000,
            List.of("minecraft:diamond|2"),
            500_000L,
            4,
            false,
            null,
            4
        );

        W4ProductionLedger.W4ProductionLedgerData ledger = W4ProductionLedger.W4ProductionLedgerData.createForTest();
        MemStore store = new MemStore("minecraft:overworld");
        ItemStackHandler in = new ItemStackHandler(4);
        ItemStackHandler cat = new ItemStackHandler(2);
        ItemStackHandler out = new ItemStackHandler(4);
        MemSource src = new MemSource(10000, 100000);
        MemMana mana = new MemMana(200000, 1000000);
        MemEnergy fe = new MemEnergy(50_000_000L, 100_000_000L, 10_000_000L);

        // Unauthorized W4 with bulk inputs in regular input hatch (no separate catalyst hatch):
        // 1) 0 FE + empty output -> MUST report STATUS_POWER_PAUSED (3), NOT STATUS_AWAITING_AUTH (8)
        ItemStackHandler sharedIn = new ItemStackHandler(4);
        sharedIn.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 4));
        sharedIn.setStackInSlot(1, new ItemStack(Items.DIAMOND, 1));
        ItemStackHandler singleOut = new ItemStackHandler(1);
        MemEnergy zeroFe = new MemEnergy(0L, 100_000_000L, 10_000_000L);
        int stNoFe = SpaceMultiblockEngine.tickEngine(
            reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
            0L, store, List.of(sharedIn), List.of(), List.of(singleOut), List.of(), List.of(src), List.of(mana), List.of(zeroFe), false
        );
        check(stNoFe == SpaceMultiblockEngine.STATUS_POWER_PAUSED
            && sharedIn.getStackInSlot(0).getCount() == 4
            && ledger.size() == 0,
            "S8-0a: Unauthorized W4 with bulk inputs + 0 FE reports STATUS_POWER_PAUSED (3) with 0 consumed");

        // 2) Full FE + full single output slot (64 dirt) -> MUST report STATUS_OUTPUT_FULL (4), NOT STATUS_AWAITING_AUTH (8)
        singleOut.setStackInSlot(0, new ItemStack(Items.DIRT, 64));
        int stOutFull = SpaceMultiblockEngine.tickEngine(
            reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
            1L, store, List.of(sharedIn), List.of(), List.of(singleOut), List.of(), List.of(src), List.of(mana), List.of(fe), false
        );
        check(stOutFull == SpaceMultiblockEngine.STATUS_OUTPUT_FULL
            && sharedIn.getStackInSlot(0).getCount() == 4
            && ledger.size() == 0,
            "S8-0b: Unauthorized W4 with bulk inputs + full output reports STATUS_OUTPUT_FULL (4) with 0 consumed");

        // 3) Unauthorized W4 with stardust inputs loaded -> MUST report STATUS_AWAITING_AUTH (8) with 0 consumed
        ItemStackHandler starIn = new ItemStackHandler(4);
        starIn.setStackInSlot(0, new ItemStack(Items.AMETHYST_SHARD, 4));
        int stStarNoAuth = SpaceMultiblockEngine.tickEngine(
            reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
            2L, store, List.of(starIn), List.of(), List.of(out), List.of(), List.of(src), List.of(mana), List.of(fe), false
        );
        check(stStarNoAuth == SpaceMultiblockEngine.STATUS_AWAITING_AUTH
            && starIn.getStackInSlot(0).getCount() == 4
            && ledger.size() == 0,
            "S8-0c: Unauthorized W4 with stardust inputs still reports STATUS_AWAITING_AUTH (8) with 0 consumed");

        // Unauthorized W4 runs non-authorized bulk keep recipe -> completes, returns keep sample, writes 0 ledger records!
        in.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 4));
        cat.setStackInSlot(0, new ItemStack(Items.DIAMOND, 1));
        int st = SpaceMultiblockEngine.tickEngine(
            reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
            3L, store, List.of(in), List.of(cat), List.of(out), List.of(), List.of(src), List.of(mana), List.of(fe), false
        );
        check(st == SpaceMultiblockEngine.STATUS_RUNNING, "S8: W4 non-authorized bulk recipe starts without W4 auth");
        for (int t = 4; t <= 7; t++) {
            st = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
                t, store, List.of(in), List.of(cat), List.of(out), List.of(), List.of(src), List.of(mana), List.of(fe), false
            );
        }
        check(st == SpaceMultiblockEngine.STATUS_IDLE, "S8: W4 bulk recipe finishes cleanly to IDLE on completion tick");
        int stIdleAfter = SpaceMultiblockEngine.tickEngine(
            reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
            8L, store, List.of(in), List.of(cat), List.of(out), List.of(), List.of(src), List.of(mana), List.of(fe), false
        );
        check(stIdleAfter == SpaceMultiblockEngine.STATUS_AWAITING_AUTH,
            "S8: Unauthorized empty W4 still prompts STATUS_AWAITING_AUTH for stardust recipe");
        check(out.getStackInSlot(0).is(Items.DIAMOND) && out.getStackInSlot(0).getCount() == 2,
            "S8: W4 bulk recipe delivers 2x output");
        check(cat.getStackInSlot(0).is(Items.DIAMOND) && cat.getStackInSlot(0).getCount() == 1,
            "S8: W4 bulk recipe returns 1x escrowed keep sample");
        check(ledger.size() == 0, "S8: W4 non-authorized bulk recipe NEVER writes W4ProductionLedger (05.20 protected)");

        // Even WITH W4 authorization set, non-authorized bulk recipe STILL writes 0 ledger records, while stardust writes 1!
        UUID playerUuid = UUID.randomUUID();
        UUID teamUuid = UUID.randomUUID();
        W4ProductionLedger.OwnerIdentity teamOwner = W4ProductionLedger.teamOwner(teamUuid, "Alpha");
        check(SpaceMultiblockEngine.authorizeW4Initiator(store, playerUuid, "Alice", false, false, teamOwner, 100L),
            "S8: W4 authorization succeeds");
        in.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 4));
        for (int t = 10; t <= 18; t++) {
            st = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
                t, store, List.of(in), List.of(cat), List.of(out), List.of(), List.of(src), List.of(mana), List.of(fe), false
            );
        }
        check(ledger.size() == 0, "S8: Authorized W4 running bulk recipe still writes 0 ledger records");

        // Now run authorized stardust -> records exactly 1 entry in W4ProductionLedger!
        in.setStackInSlot(0, new ItemStack(Items.AMETHYST_SHARD, 4));
        for (int t = 20; t <= 30; t++) {
            st = SpaceMultiblockEngine.tickEngine(
                reg, null, ledger, SpaceMultiblockEngine.ID_ASTRAL_MANA_TOWER, pos, "minecraft:overworld",
                t, store, List.of(in), List.of(cat), List.of(out), List.of(), List.of(src), List.of(mana), List.of(fe), false
            );
        }
        check(ledger.size() == 1 && ledger.hasOwnerRecord(teamOwner.ownerKey()),
            "S8: Authorized W4 stardust recipe records exactly 1 completion in W4ProductionLedger");
    }
}
