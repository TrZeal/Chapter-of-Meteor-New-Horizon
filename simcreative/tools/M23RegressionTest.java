import com.cmnh.curvymagic.space.SpaceMultiblockEngine;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Offline JVM regression test suite directly executing CMNHcore 0.15.0 SpaceMultiblockEngine
 * against real NeoForge 21.1.268 + Minecraft 1.21.1 registries and ItemStackHandler:
 *  1) Suite 1: All 6 M2.3 factories (D1/L3/T1/L5/W2/D2) x 10 consecutive batches exact ledgers
 *  2) Suite 2: D1 rejectModifiedInputs purity check (never consumes modified stacks, never blocks valid slots)
 *  3) Suite 3: L3 Yellow Peach multi-stack output (160 = 64+64+32): rejects 2 empty slots, accepts 3
 *  4) Suite 4: Keep-sample isolation (no sample, consume+keep overlap, mid-run lock, completion/removal return)
 *  5) Suite 5: Output-full pause, power-pause + NBT restart, 64-bit long FE (>2^31), callback crash & WAL safety
 *  6) Suite 6: Existing 4 space/stellar multiblocks (L1/L2/M3/G1) zero regression
 */
public final class M23RegressionTest {
    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAIL: " + msg);
        }
        passed++;
        System.out.println("  OK: " + msg);
    }

    private static class MemStore implements SpaceMultiblockEngine.StateStore {
        CompoundTag tag = new CompoundTag();
        String dim = "minecraft:overworld";
        int dirtyCalls = 0;
        Runnable onBeforeWrite = null;
        Runnable onAfterWrite = null;
        Runnable onMarkDirty = null;

        MemStore() {}
        MemStore(String dim) { this.dim = dim; }

        @Override public CompoundTag getCustomData() { return tag; }
        @Override public void setCustomData(CompoundTag t) {
            if (onBeforeWrite != null) onBeforeWrite.run();
            this.tag = t != null ? t.copy() : new CompoundTag();
            if (onAfterWrite != null) onAfterWrite.run();
        }
        @Override public void markDirty() {
            dirtyCalls++;
            if (onMarkDirty != null) onMarkDirty.run();
        }
        @Override public String dimensionId() { return dim; }
    }

    private static class MemEnergy implements SpaceMultiblockEngine.EnergyPort {
        long stored;
        final long max;
        final long maxExtract;
        long totalDrained = 0L;

        MemEnergy(long stored, long max, long maxExtract) {
            this.stored = stored;
            this.max = max;
            this.maxExtract = maxExtract;
        }

        @Override public long getEnergyStored() { return stored; }
        @Override public long getMaxEnergyStored() { return max; }
        @Override public long extractEnergy(long want, boolean simulate) {
            long take = Math.min(stored, Math.min(maxExtract, Math.max(0L, want)));
            if (!simulate) {
                stored -= take;
                totalDrained += take;
            }
            return take;
        }
        @Override public void markDirty() { }
    }

    private static class MemFluid implements SpaceMultiblockEngine.FluidPort {
        FluidStack fluid;
        final int capacity;

        MemFluid(FluidStack initial, int capacity) {
            this.fluid = initial.copy();
            this.capacity = capacity;
        }

        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return fluid; }
        @Override public FluidStack drain(FluidStack res, IFluidHandler.FluidAction action) {
            if (fluid.isEmpty() || !FluidStack.isSameFluidSameComponents(fluid, res)) return FluidStack.EMPTY;
            int take = Math.min(fluid.getAmount(), res.getAmount());
            if (take <= 0) return FluidStack.EMPTY;
            FluidStack out = fluid.copyWithAmount(take);
            if (action.execute()) {
                fluid = fluid.getAmount() == take ? FluidStack.EMPTY : fluid.copyWithAmount(fluid.getAmount() - take);
            }
            return out;
        }
        @Override public int fill(FluidStack res, IFluidHandler.FluidAction action) {
            if (res.isEmpty()) return 0;
            if (!fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, res)) return 0;
            int space = capacity - (fluid.isEmpty() ? 0 : fluid.getAmount());
            int add = Math.min(space, res.getAmount());
            if (add > 0 && action.execute()) {
                fluid = fluid.isEmpty() ? res.copyWithAmount(add) : fluid.copyWithAmount(fluid.getAmount() + add);
            }
            return add;
        }
        @Override public void markDirty() { }
    }

    private static class MemSource implements SpaceMultiblockEngine.SourcePort {
        int amount;
        final int max;
        int totalDrained = 0;

        MemSource(int amount, int max) {
            this.amount = amount;
            this.max = max;
        }

        @Override public int getSource() { return amount; }
        @Override public int getMaxSource() { return max; }
        @Override public int extractSource(int want, boolean simulate) {
            int take = Math.min(amount, Math.max(0, want));
            if (!simulate) {
                amount -= take;
                totalDrained += take;
            }
            return take;
        }
        @Override public int receiveSource(int add, boolean simulate) {
            int put = Math.min(max - amount, Math.max(0, add));
            if (!simulate) amount += put;
            return put;
        }
        @Override public void markDirty() { }
    }

    private static int countItem(ItemStackHandler h, Item item) {
        int sum = 0;
        for (int s = 0; s < h.getSlots(); s++) {
            ItemStack st = h.getStackInSlot(s);
            if (!st.isEmpty() && st.is(item)) sum += st.getCount();
        }
        return sum;
    }

    private static int runTicks(
        HolderLookup.Provider reg,
        ResourceLocation machineId,
        BlockPos pos,
        String dim,
        MemStore store,
        ItemStackHandler in,
        ItemStackHandler cat,
        ItemStackHandler out,
        List<SpaceMultiblockEngine.FluidPort> fluids,
        List<SpaceMultiblockEngine.SourcePort> sources,
        List<SpaceMultiblockEngine.EnergyPort> energies,
        int ticks
    ) {
        int last = SpaceMultiblockEngine.STATUS_IDLE;
        for (int t = 0; t < ticks; t++) {
            last = SpaceMultiblockEngine.tickEngine(
                reg, null, machineId, pos, dim, t, store,
                List.of(in), List.of(cat), List.of(out),
                fluids, sources, List.of(), energies, false
            );
        }
        return last;
    }

    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Bind item tags in standalone JVM (datapacks are not loaded in Bootstrap-only mode)
        TagKey<Item> steelTag = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/steel"));
        BuiltInRegistries.ITEM.bindTags(Map.of(
            steelTag, List.of(
                BuiltInRegistries.ITEM.wrapAsHolder(Items.OAK_PLANKS),
                BuiltInRegistries.ITEM.wrapAsHolder(Items.SPRUCE_PLANKS)
            )
        ));
        HolderLookup.Provider reg = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        BlockPos pos = new BlockPos(10, 64, 10);

        System.out.println("=== Suite 1: M2.3 Six Factories x 10 Consecutive Batches ===");
        testSuite1_TenBatchesAllSix(reg, pos);

        System.out.println("=== Suite 2: D1 Pure Component Rejection ===");
        testSuite2_D1PureFilter(reg, pos);

        System.out.println("=== Suite 3: L3 Multi-Stack Output (160 = 64+64+32) ===");
        testSuite3_L3MultiStack(reg, pos);

        System.out.println("=== Suite 4: Keep-Sample Isolation, Escrow Lock & Removal ===");
        testSuite4_KeepSampleEscrow(reg, pos);

        System.out.println("=== Suite 5: Pause/Restart, 64-bit FE, Callback Crash & WAL Safety ===");
        testSuite5_FaultsAndConservation(reg, pos);

        System.out.println("=== Suite 6: Existing L1/L2/M3/G1 Zero Regression ===");
        testSuite6_LegacyFourZeroRegression(reg, pos);

        System.out.println("=== Suite 7: M2.3 Audit Round-1 P1-1..4 Fault Injection, P2 Status & Production PART_CACHE ===");
        testSuite7_AuditP1FaultsAndP2(reg, pos);

        System.out.println("=== Suite 8: M2.3 Audit Round-2 P1-1..3 (Post-Commit, Persistent Write-Deny, Cross-Dim & Flush) ===");
        testSuite8_AuditRound2P1(reg, pos);

        System.out.println("=== Suite 9: M2.3 Audit Round-3 P1-1..3 & P2 (TxId Idempotency, Safe Removal, PendingFeTick WAL, Machine Ownership) ===");
        testSuite9_AuditRound3P1AndP2(reg, pos);

        System.out.println("=== Suite 10: M2.3 Audit Round-4 P1-1..2 & P2 (Instance Ownership, Non-Cancelable Handoff, Restart Staging Audit, getStatus Parts Guard) ===");
        testSuite10_AuditRound4Final(reg, pos);

        System.out.println("=== Suite 11: M2.3 Audit Round-5 P1-1..2 & P2-1 (Transient Read Retry, Legacy Dedup, SavedData Component Audit, Pure Fluid Guard) ===");
        testSuite11_AuditRound5Final(reg, pos);

        System.out.println("=== Suite 12: M2.3 Audit Round-6 P1 & P2 (Canonical SHA-256 Legacy Dedup Across New Wrappers/Reload + Server-Scoped Unload Eviction) ===");
        testSuite12_AuditRound6Final(reg, pos);

        System.out.println("=== Suite 13: M2.3 Audit Round-7 P1-1..2 (Save-Bound Receipt Isolation + Per-TrackingId Failed Removal Queue) ===");
        testSuite13_AuditRound7Final(reg, pos);

        System.out.println("=== Suite 14: Plan A Multi-Planet L2 Dimension Diagnostic & Cross-Planet Processing ===");
        testSuite14_MultiPlanetL2DimensionDiagnostic(reg, pos);

        System.out.println("ALL M2.3 JAVA REGRESSION TESTS PASSED (" + passed + " assertions)");
    }

    private static void testSuite1_TenBatchesAllSix(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearAllRecipes();

        // 1. D1: 16,384 FE/t x 160t = 2,621,440 FE; 5 main->sub + 5 sub->main = 10 batches
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:d1/main2", SpaceMultiblockEngine.ID_RELIC_APPRAISAL.toString(), null,
                List.of("minecraft:experience_bottle|2", "minecraft:amethyst_shard|1", "minecraft:paper|4"),
                List.of(), List.of(), 0, 0, List.of("minecraft:quartz|1"),
                16384L, 160, true, null, 160
            );
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:d1/sub2", SpaceMultiblockEngine.ID_RELIC_APPRAISAL.toString(), null,
                List.of("minecraft:experience_bottle|2", "minecraft:quartz|1", "minecraft:paper|4"),
                List.of(), List.of(), 0, 0, List.of("minecraft:amethyst_shard|1"),
                16384L, 160, true, null, 160
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 65536L);
            in.setStackInSlot(0, new ItemStack(Items.EXPERIENCE_BOTTLE, 20));
            in.setStackInSlot(1, new ItemStack(Items.PAPER, 40));
            in.setStackInSlot(2, new ItemStack(Items.AMETHYST_SHARD, 1));

            for (int round = 0; round < 5; round++) {
                // Forward: amethyst -> quartz
                runTicks(reg, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld",
                    store, in, cat, out, List.of(), List.of(), List.of(fe), 161);
                ItemStack q = out.extractItem(0, 1, false);
                check(q.is(Items.QUARTZ) && q.getCount() == 1, "D1 round " + (round + 1) + " forward -> quartz");
                in.insertItem(2, q, false);
                // Reverse: quartz -> amethyst
                runTicks(reg, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld",
                    store, in, cat, out, List.of(), List.of(), List.of(fe), 161);
                ItemStack a = out.extractItem(0, 1, false);
                check(a.is(Items.AMETHYST_SHARD) && a.getCount() == 1, "D1 round " + (round + 1) + " reverse -> amethyst");
                in.insertItem(2, a, false);
            }
            check(countItem(in, Items.EXPERIENCE_BOTTLE) == 0 && countItem(in, Items.PAPER) == 0
                && countItem(in, Items.AMETHYST_SHARD) == 1 && fe.totalDrained == 26_214_400L,
                "D1 10 batches exact ledger (20 exp, 40 paper, 1 crystal returned, 26,214,400 FE)");
        }

        // 2. L3: 32,000 FE/t x 160t = 5,120,000 FE; 10 consecutive batches -> 1,600 yellow peach
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:l3/yellow_peach", SpaceMultiblockEngine.ID_PEACH_PREFAB.toString(), null,
                List.of("minecraft:yellow_concrete|32", "minecraft:gold_ingot|4"),
                List.of(), List.of("minecraft:water|1000"), 0, 0, List.of("minecraft:yellow_terracotta|160"),
                32000L, 160, false, null, 160
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(18);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(27);
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 10_000), 16_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 65536L);
            for (int s = 0; s < 5; s++) in.setStackInSlot(s, new ItemStack(Items.YELLOW_CONCRETE, 64));
            in.setStackInSlot(5, new ItemStack(Items.GOLD_INGOT, 40));

            runTicks(reg, SpaceMultiblockEngine.ID_PEACH_PREFAB, pos, "minecraft:overworld",
                store, in, cat, out, List.of(water), List.of(), List.of(fe), 1610);
            check(countItem(in, Items.YELLOW_CONCRETE) == 0 && countItem(in, Items.GOLD_INGOT) == 0
                && water.fluid.isEmpty() && countItem(out, Items.YELLOW_TERRACOTTA) == 1600
                && fe.totalDrained == 51_200_000L,
                "L3 10 batches exact ledger (320 concrete, 40 brass, 10B water -> 1600 peach, 51,200,000 FE)");
        }

        // 3. T1: 192,000 FE/t x 240t = 46,080,000 FE; 10 consecutive batches w/ #tag + fluid + keep sample
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:t1/plate", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:iron_block|1"),
                List.of("minecraft:lava|500"), 0, 0, List.of("minecraft:iron_block|8", "minecraft:coal|2"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemFluid oil = new MemFluid(new FluidStack(Fluids.LAVA, 5_000), 16_000);
            MemEnergy fe = new MemEnergy(1_000_000_000L, 1_000_000_000L, 262144L);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 64));
            in.setStackInSlot(1, new ItemStack(Items.SPRUCE_PLANKS, 16));
            cat.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 1));

            runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(oil), List.of(), List.of(fe), 2410);
            check(countItem(in, Items.OAK_PLANKS) == 0 && countItem(in, Items.SPRUCE_PLANKS) == 0
                && oil.fluid.isEmpty() && countItem(out, Items.IRON_BLOCK) == 80
                && countItem(out, Items.COAL) == 20 && countItem(cat, Items.IRON_BLOCK) == 1
                && fe.totalDrained == 460_800_000L,
                "T1 10 batches exact ledger (80 #tag, 5000mB fluid, keep intact -> 80 plates + 20 bitumen, 460.8M FE)");
        }

        // 4. L5: 64,000 FE/t x 300t = 19,200,000 FE; 10 batches w/ fluid + 1,200 Source + keep
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:l5/matrix", SpaceMultiblockEngine.ID_BOOKWYRM_PRINT.toString(), null,
                List.of("minecraft:diamond|2", "minecraft:lapis_lazuli|2"), List.of("minecraft:book|1"),
                List.of("minecraft:water|540"), 1200, 0, List.of("minecraft:book|10"),
                64000L, 300, false, null, 300
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemFluid xp = new MemFluid(new FluidStack(Fluids.WATER, 5_400), 16_000);
            MemSource src = new MemSource(12_000, 20_000);
            MemEnergy fe = new MemEnergy(500_000_000L, 500_000_000L, 131072L);
            in.setStackInSlot(0, new ItemStack(Items.DIAMOND, 20));
            in.setStackInSlot(1, new ItemStack(Items.LAPIS_LAZULI, 20));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));

            runTicks(reg, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld",
                store, in, cat, out, List.of(xp), List.of(src), List.of(fe), 3010);
            check(countItem(in, Items.DIAMOND) == 0 && countItem(in, Items.LAPIS_LAZULI) == 0
                && xp.fluid.isEmpty() && src.amount == 0 && src.totalDrained == 12_000
                && countItem(out, Items.BOOK) == 100 && countItem(cat, Items.BOOK) == 1
                && fe.totalDrained == 192_000_000L,
                "L5 10 batches exact ledger (20+20, 5400mB xp, 12000 source, keep intact -> 100 matrix, 192M FE)");
        }

        // 5. W2: 256,000 FE/t x 320t = 81,920,000 FE; 10 batches w/ 3,200 Source + keep + stall when source out
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:w2/pewter", SpaceMultiblockEngine.ID_SPIRIT_CASTING.toString(), null,
                List.of("minecraft:iron_ingot|4", "minecraft:gold_ingot|4", "minecraft:amethyst_shard|2"),
                List.of("minecraft:netherite_ingot|1"), List.of(), 3200, 0,
                List.of("minecraft:netherite_ingot|10"),
                256000L, 320, false, null, 320
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemSource src = new MemSource(32_000, 40_000);
            MemEnergy fe = new MemEnergy(1_000_000_000L, 1_000_000_000L, 524288L);
            in.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 44)); // extra 4 for 11th batch
            in.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 44));
            in.setStackInSlot(2, new ItemStack(Items.AMETHYST_SHARD, 22));
            cat.setStackInSlot(0, new ItemStack(Items.NETHERITE_INGOT, 1));

            runTicks(reg, SpaceMultiblockEngine.ID_SPIRIT_CASTING, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(src), List.of(fe), 3250);
            check(countItem(in, Items.IRON_INGOT) == 4 && countItem(in, Items.GOLD_INGOT) == 4
                && countItem(in, Items.AMETHYST_SHARD) == 2 && src.amount == 0 && src.totalDrained == 32_000
                && countItem(out, Items.NETHERITE_INGOT) == 100 && countItem(cat, Items.NETHERITE_INGOT) == 1
                && fe.totalDrained == 819_200_000L,
                "W2 10 batches exact ledger (32000 source -> 100 pewter, cleanly stalls on 11th when source empty)");
        }

        // 6. D2: 512,000 FE/t x 320t = 163,840,000 FE; 10 batches w/ 4 items + fluid + keep
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:d2/processor", SpaceMultiblockEngine.ID_MAGNETIC_WORKS.toString(), null,
                List.of("minecraft:redstone|4", "minecraft:lapis_lazuli|4", "minecraft:emerald|4", "minecraft:copper_ingot|4"),
                List.of("minecraft:repeater|1"), List.of("minecraft:water|250"), 0, 0,
                List.of("minecraft:repeater|10"),
                512000L, 320, false, null, 320
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemFluid lube = new MemFluid(new FluidStack(Fluids.WATER, 2_500), 16_000);
            MemEnergy fe = new MemEnergy(2_000_000_000L, 2_000_000_000L, 1_048_576L);
            in.setStackInSlot(0, new ItemStack(Items.REDSTONE, 40));
            in.setStackInSlot(1, new ItemStack(Items.LAPIS_LAZULI, 40));
            in.setStackInSlot(2, new ItemStack(Items.EMERALD, 40));
            in.setStackInSlot(3, new ItemStack(Items.COPPER_INGOT, 40));
            cat.setStackInSlot(0, new ItemStack(Items.REPEATER, 1));

            runTicks(reg, SpaceMultiblockEngine.ID_MAGNETIC_WORKS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(lube), List.of(), List.of(fe), 3210);
            check(countItem(in, Items.REDSTONE) == 0 && countItem(in, Items.LAPIS_LAZULI) == 0
                && countItem(in, Items.EMERALD) == 0 && countItem(in, Items.COPPER_INGOT) == 0
                && lube.fluid.isEmpty() && countItem(out, Items.REPEATER) == 100
                && countItem(cat, Items.REPEATER) == 1 && fe.totalDrained == 1_638_400_000L,
                "D2 10 batches exact ledger (40x4 items, 2500mB oil, keep intact -> 100 units, 1.6384G FE)");
        }
    }

    private static void testSuite2_D1PureFilter(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearAllRecipes();
        SpaceMultiblockEngine.registerFactoryRecipe(
            "test:d1/pure", SpaceMultiblockEngine.ID_RELIC_APPRAISAL.toString(), null,
            List.of("minecraft:experience_bottle|2", "minecraft:amethyst_shard|1", "minecraft:paper|4"),
            List.of(), List.of(), 0, 0, List.of("minecraft:quartz|1"),
            16384L, 10, true, null, 10
        );
        MemStore store = new MemStore();
        ItemStackHandler in = new ItemStackHandler(9);
        ItemStackHandler cat = new ItemStackHandler(1);
        ItemStackHandler out = new ItemStackHandler(9);
        MemEnergy fe = new MemEnergy(10_000_000L, 10_000_000L, 65536L);

        // Slot 0 has renamed amethyst -> MUST be rejected with 0 consumption!
        ItemStack renamed = new ItemStack(Items.AMETHYST_SHARD, 1);
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Renamed Crystal"));
        in.setStackInSlot(0, renamed);
        in.setStackInSlot(1, new ItemStack(Items.EXPERIENCE_BOTTLE, 2));
        in.setStackInSlot(2, new ItemStack(Items.PAPER, 4));

        int st1 = runTicks(reg, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld",
            store, in, cat, out, List.of(), List.of(), List.of(fe), 15);
        check(st1 == SpaceMultiblockEngine.STATUS_IDLE && !in.getStackInSlot(0).isEmpty()
            && countItem(in, Items.EXPERIENCE_BOTTLE) == 2 && countItem(in, Items.PAPER) == 4 && fe.totalDrained == 0L,
            "D1 rejects renamed/custom-component input with ZERO consumption");

        // Now place a PURE amethyst in slot 3 alongside the renamed one in slot 0 -> MUST NOT block slot 3!
        in.setStackInSlot(3, new ItemStack(Items.AMETHYST_SHARD, 1));
        runTicks(reg, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld",
            store, in, cat, out, List.of(), List.of(), List.of(fe), 15);
        check(!in.getStackInSlot(0).isEmpty() && !in.getStackInSlot(0).isComponentsPatchEmpty(),
            "D1 leaves modified stack in slot 0 untouched");
        check(in.getStackInSlot(3).isEmpty() && countItem(out, Items.QUARTZ) == 1,
            "D1 processes valid pure stack in slot 3 without being blocked by modified slot 0");
    }

    private static void testSuite3_L3MultiStack(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearAllRecipes();
        SpaceMultiblockEngine.registerFactoryRecipe(
            "test:l3/yellow_peach", SpaceMultiblockEngine.ID_PEACH_PREFAB.toString(), null,
            List.of("minecraft:yellow_concrete|32", "minecraft:gold_ingot|4"),
            List.of(), List.of("minecraft:water|1000"), 0, 0, List.of("minecraft:yellow_terracotta|160"),
            32000L, 10, false, null, 10
        );
        MemStore store = new MemStore();
        ItemStackHandler in = new ItemStackHandler(9);
        ItemStackHandler cat = new ItemStackHandler(1);
        ItemStackHandler out = new ItemStackHandler(9);
        MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 2_000), 16_000);
        MemEnergy fe = new MemEnergy(10_000_000L, 10_000_000L, 65536L);

        in.setStackInSlot(0, new ItemStack(Items.YELLOW_CONCRETE, 32));
        in.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 4));
        // Fill 7 of 9 output slots with stone -> ONLY 2 empty slots left!
        for (int s = 0; s < 7; s++) out.setStackInSlot(s, new ItemStack(Items.STONE, 64));

        int stBlocked = runTicks(reg, SpaceMultiblockEngine.ID_PEACH_PREFAB, pos, "minecraft:overworld",
            store, in, cat, out, List.of(water), List.of(), List.of(fe), 5);
        check(stBlocked == SpaceMultiblockEngine.STATUS_OUTPUT_FULL
            && countItem(in, Items.YELLOW_CONCRETE) == 32 && water.fluid.getAmount() == 2_000 && fe.totalDrained == 0L,
            "L3 refuses to start Yellow Peach (160) with only 2 empty output slots (0 consumed)");

        // Free slot 6 -> now 3 empty slots (64 + 64 + 32 = 160)!
        out.setStackInSlot(6, ItemStack.EMPTY);
        runTicks(reg, SpaceMultiblockEngine.ID_PEACH_PREFAB, pos, "minecraft:overworld",
            store, in, cat, out, List.of(water), List.of(), List.of(fe), 15);
        check(countItem(out, Items.YELLOW_TERRACOTTA) == 160
            && out.getStackInSlot(6).getCount() == 64 && out.getStackInSlot(7).getCount() == 64
            && out.getStackInSlot(8).getCount() == 32,
            "L3 starts cleanly with 3 empty slots and lands exact 64 + 64 + 32 = 160");
    }

    private static void testSuite4_KeepSampleEscrow(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearAllRecipes();
        // Overlap recipe: consumes 2 diamonds AND keeps 1 diamond (requires >= 3 total!)
        SpaceMultiblockEngine.registerFactoryRecipe(
            "test:keep/overlap", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
            List.of("minecraft:diamond|2"), List.of("minecraft:diamond|1"),
            List.of(), 0, 0, List.of("minecraft:emerald|5"),
            1000L, 10, false, null, 10
        );

        // 4a: Missing keep / overlap insufficient (only 2 diamonds -> < consume(2) + keep(1))
        {
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemEnergy fe = new MemEnergy(1_000_000L, 1_000_000L, 10_000L);
            in.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));

            int st = runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 5);
            check(st == SpaceMultiblockEngine.STATUS_IDLE && countItem(in, Items.DIAMOND) == 2 && fe.totalDrained == 0L,
                "Keep overlap: 2 diamonds rejected when recipe requires consume(2) + keep(1)");

            // Add 1 more diamond (now 3) -> starts, escrows 1 diamond physically out of slots during run!
            in.setStackInSlot(0, new ItemStack(Items.DIAMOND, 3));
            int mid = runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 3);
            check(mid == SpaceMultiblockEngine.STATUS_RUNNING
                && countItem(in, Items.DIAMOND) == 0 && countItem(cat, Items.DIAMOND) == 0,
                "Keep escrow: sample is physically locked out of input/catalyst slots mid-run (cannot be stolen)");
            check(store.tag.getCompound(SpaceMultiblockEngine.NBT_JOB).contains(SpaceMultiblockEngine.NBT_BATCH_ID),
                "Keep escrow: active job persists unique batchId in NBT");

            // Finish remaining ticks -> returns exact 1 diamond + delivers 5 emeralds
            runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 10);
            check(countItem(in, Items.DIAMOND) == 1 && countItem(out, Items.EMERALD) == 5,
                "Keep escrow: exact 1 keep sample returned and 5 outputs delivered on completion");
        }

        // 4b: Mid-run removal via settleRemoval -> returns ONLY escrowed keep sample, NEVER unfinished outputs
        {
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemEnergy fe = new MemEnergy(1_000_000L, 1_000_000L, 10_000L);
            in.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
            cat.setStackInSlot(0, new ItemStack(Items.DIAMOND, 1));

            runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 4);
            SpaceMultiblockEngine.RemovalDrops drops1 = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            int dropDiamonds = drops1.verifiedDrops().stream().filter(s -> s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
            int dropEmeralds = drops1.verifiedDrops().stream().filter(s -> s.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum();
            check(dropDiamonds == 1 && dropEmeralds == 0,
                "Mid-run MachineRemovedEvent: drops escrowed keep (1) ONLY, 0 unfinished outputs, 0 consumed input dupes");
            SpaceMultiblockEngine.RemovalDrops drops2 = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            check(drops2.verifiedDrops().isEmpty(),
                "Mid-run MachineRemovedEvent: second call drops 0 (atomic NBT clear)");
        }
    }

    private static void testSuite5_FaultsAndConservation(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearAllRecipes();
        // 5a: Output-full pause + NBT restart + Power pause + NBT restart
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:pause/job", SpaceMultiblockEngine.ID_MAGNETIC_WORKS.toString(), null,
                List.of("minecraft:iron_ingot|2"), List.of("minecraft:gold_ingot|1"),
                List.of(), 0, 0, List.of("minecraft:diamond|4"),
                10_000L, 10, false, null, 10
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(1);
            MemEnergy fe = new MemEnergy(40_000L, 1_000_000L, 10_000L);
            in.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2));
            cat.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 1));

            // Run 5 ticks -> 40k FE paid (4 ticks), 5th tick pauses on power!
            int stPow = runTicks(reg, SpaceMultiblockEngine.ID_MAGNETIC_WORKS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 6);
            check(stPow == SpaceMultiblockEngine.STATUS_POWER_PAUSED && fe.totalDrained == 40_000L,
                "Power pause preserves exact 40,000 FE paid without losing progress");

            // Simulate chunk unload & restart by cloning NBT into a fresh MemStore
            MemStore restarted = new MemStore();
            restarted.tag = store.tag.copy();
            // Fill output slot before finishing so it hits STATUS_OUTPUT_FULL
            out.setStackInSlot(0, new ItemStack(Items.STONE, 64));
            fe.stored = 100_000L;
            int stFull = runTicks(reg, SpaceMultiblockEngine.ID_MAGNETIC_WORKS, pos, "minecraft:overworld",
                restarted, in, cat, out, List.of(), List.of(), List.of(fe), 8);
            check(stFull == SpaceMultiblockEngine.STATUS_OUTPUT_FULL && fe.totalDrained == 100_000L
                && countItem(out, Items.DIAMOND) == 0 && countItem(cat, Items.GOLD_INGOT) == 0,
                "Output-full pause after restart pays exact remaining 60k FE (total 100k) and holds outputs/keep");

            // Clear output slot -> delivers exact 4 diamonds + returns 1 gold keep ONCE
            out.setStackInSlot(0, ItemStack.EMPTY);
            int stDone = runTicks(reg, SpaceMultiblockEngine.ID_MAGNETIC_WORKS, pos, "minecraft:overworld",
                restarted, in, cat, out, List.of(), List.of(), List.of(fe), 2);
            check(stDone == SpaceMultiblockEngine.STATUS_IDLE && countItem(out, Items.DIAMOND) == 4
                && countItem(cat, Items.GOLD_INGOT) == 1 && fe.totalDrained == 100_000L,
                "Clearing output slot settles exact 4 outputs + 1 keep sample with zero double-charge");
        }

        // 5b: 64-bit long FE (> Integer.MAX_VALUE = 2,147,483,647) + per-hatch throughput cap
        {
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:fe64/stellar", SpaceMultiblockEngine.ID_STELLAR_FURNACE.toString(), null,
                List.of("minecraft:coal|1"), List.of(), List.of(), 0, 0,
                List.of("minecraft:diamond|4"),
                16_000_000L, 200, false, null, 200 // 3,200,000,000 FE (> 2^31)
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.COAL, 1));

            // Single capped hatch (4,194,304 FE/t < 16M FE/t) MUST NOT start or fake progress!
            MemEnergy singleHatch = new MemEnergy(4_000_000_000L, 4_000_000_000L, 4_194_304L);
            int stCap = runTicks(reg, SpaceMultiblockEngine.ID_STELLAR_FURNACE, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(singleHatch), 3);
            check(stCap == SpaceMultiblockEngine.STATUS_POWER_PAUSED && singleHatch.totalDrained == 0L,
                "64-bit FE: single 4,194,304 FE/t hatch cannot satisfy 16M FE/t (zero fake progress)");

            // Four parallel 4,194,304 FE/t hatches (= 16,777,216 FE/t >= 16M FE/t) complete 3.2B FE cleanly!
            List<SpaceMultiblockEngine.EnergyPort> fourHatches = List.of(
                new MemEnergy(1_000_000_000L, 1_000_000_000L, 4_194_304L),
                new MemEnergy(1_000_000_000L, 1_000_000_000L, 4_194_304L),
                new MemEnergy(1_000_000_000L, 1_000_000_000L, 4_194_304L),
                new MemEnergy(1_000_000_000L, 1_000_000_000L, 4_194_304L)
            );
            runTicks(reg, SpaceMultiblockEngine.ID_STELLAR_FURNACE, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), fourHatches, 202);
            long totalPaid = fourHatches.stream().mapToLong(p -> ((MemEnergy) p).totalDrained).sum();
            check(totalPaid == 3_200_000_000L && countItem(out, Items.DIAMOND) == 4,
                "64-bit FE: exact 3,200,000,000 FE (> Integer.MAX_VALUE) drained across 4 hatches -> 4 outputs");
        }

        // 5c: Output insertItem throws AFTER landing + getStackInSlot(0) throws ONCE -> no cross-slot dupe, UNVERIFIED + LOCK_BROKEN, removal skips Unverified!
        {
            SpaceMultiblockEngine.clearRecipes(SpaceMultiblockEngine.ID_RELIC_APPRAISAL.toString());
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:fault/out_crash", SpaceMultiblockEngine.ID_RELIC_APPRAISAL.toString(), null,
                List.of("minecraft:coal|1"), List.of(), List.of(), 0, 0,
                List.of("minecraft:diamond|1"), 100L, 1, false, null, 1
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            AtomicInteger readThrowOnce = new AtomicInteger(0);
            ItemStackHandler out = new ItemStackHandler(9) {
                @Override protected void onContentsChanged(int slot) {
                    if (slot == 0) {
                        readThrowOnce.set(1);
                        throw new RuntimeException("simulated output onContentsChanged boom");
                    }
                }
                @Override public ItemStack getStackInSlot(int slot) {
                    if (slot == 0 && readThrowOnce.compareAndSet(1, 0)) {
                        throw new RuntimeException("simulated one-shot getStackInSlot(0) crash");
                    }
                    return super.getStackInSlot(slot);
                }
            };
            MemEnergy fe = new MemEnergy(10_000L, 10_000L, 1_000L);
            in.setStackInSlot(0, new ItemStack(Items.COAL, 1));

            int stCrash = runTicks(reg, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 3);
            check(stCrash == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && SpaceMultiblockEngine.isLockBroken(store.tag),
                "Output callback+readBack crash halts at STATUS_LOCK_BROKEN");
            check(countItem(out, Items.DIAMOND) == 1 && out.getStackInSlot(1).isEmpty(),
                "Output crash stops cross-slot retry immediately (slot 1 empty, total diamonds == 1)");
            List<SpaceMultiblockEngine.RefundItemEntry> audits = SpaceMultiblockEngine.readPendingRefundItems(reg, store.tag);
            check(audits.size() == 1 && audits.get(0).isUnverified(),
                "Output crash records Unverified audit-hold entry");
            SpaceMultiblockEngine.RemovalDrops remDrops = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            check(remDrops.verifiedDrops().isEmpty() && remDrops.skippedUnverifiedCount() == 1,
                "MachineRemovedEvent skips Unverified audit-hold entry (ZERO duplicate drop on break)");
        }

        // 5d: WAL pre-commit persist throws before output insertItem -> ZERO insertItem calls!
        {
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            AtomicInteger insertCalls = new AtomicInteger(0);
            ItemStackHandler out = new ItemStackHandler(9) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    if (!simulate) insertCalls.incrementAndGet();
                    return super.insertItem(slot, stack, simulate);
                }
            };
            MemEnergy fe = new MemEnergy(10_000L, 10_000L, 1_000L);
            in.setStackInSlot(0, new ItemStack(Items.COAL, 1));

            // Start batch cleanly on tick 0
            runTicks(reg, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 1);
            // Arm store to throw on WAL write right before output delivery (write #1 = PendingFeTick, #2 = commitFeTickJob, #3 = output WAL)
            AtomicInteger writes = new AtomicInteger(0);
            store.onBeforeWrite = () -> {
                if (writes.incrementAndGet() >= 3) {
                    throw new RuntimeException("simulated WAL pre-commit persist failure");
                }
            };
            int stWal = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld", 1, store,
                List.of(in), List.of(cat), List.of(out), List.of(), List.of(), List.of(), List.of(fe), false
            );
            check(stWal == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && insertCalls.get() == 0
                && countItem(out, Items.DIAMOND) == 0,
                "WAL pre-commit persist failure aborts BEFORE insertItem (0 items issued)");
        }
    }

    private static void testSuite6_LegacyFourZeroRegression(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearAllRecipes();
        // L1: legacy 11-arg registerRecipe + unconsumed catalyst
        SpaceMultiblockEngine.registerRecipe(
            "test:l1/coords", SpaceMultiblockEngine.ID_DEEP_SPACE.toString(), null,
            List.of("minecraft:paper|4"), List.of("minecraft:compass|1"), List.of(),
            List.of("minecraft:map|1"), 4096L, 5, null, 5
        );
        // L2: moon dimension check
        SpaceMultiblockEngine.registerRecipe(
            "test:l2/moon", SpaceMultiblockEngine.ID_MOON_RABBIT.toString(), "ad_astra:moon",
            List.of("minecraft:cobblestone|64"), List.of(), List.of("minecraft:water|1000"),
            List.of("minecraft:clay_ball|8"), 16384L, 5, null, 5
        );
        // M3: speed catalyst boost (10 -> 8 ticks)
        SpaceMultiblockEngine.registerRecipe(
            "test:m3/sail", SpaceMultiblockEngine.ID_SAIL_MILL.toString(), null,
            List.of("minecraft:glass|8"), List.of(), List.of(),
            List.of("minecraft:white_banner|4"), 1000L, 10, "minecraft:spyglass", 8
        );

        // L1 check
        {
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemEnergy fe = new MemEnergy(1_000_000L, 1_000_000L, 65536L);
            in.setStackInSlot(0, new ItemStack(Items.PAPER, 4));
            cat.setStackInSlot(0, new ItemStack(Items.COMPASS, 1));
            runTicks(reg, SpaceMultiblockEngine.ID_DEEP_SPACE, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 7);
            check(countItem(out, Items.MAP) == 1 && countItem(cat, Items.COMPASS) == 1,
                "Legacy L1: 11-arg registerRecipe works with unconsumed catalyst intact");
        }

        // L2 check
        {
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 1_000), 4_000);
            MemEnergy fe = new MemEnergy(1_000_000L, 1_000_000L, 65536L);
            in.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            int wrongDim = runTicks(reg, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "minecraft:overworld",
                store, in, cat, out, List.of(water), List.of(), List.of(fe), 2);
            check(wrongDim == SpaceMultiblockEngine.STATUS_WRONG_DIM && countItem(in, Items.COBBLESTONE) == 64,
                "Legacy L2: wrong dimension blocked with STATUS_WRONG_DIM and 0 consumption");
            runTicks(reg, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "ad_astra:moon",
                store, in, cat, out, List.of(water), List.of(), List.of(fe), 7);
            check(countItem(out, Items.CLAY_BALL) == 8 && water.fluid.isEmpty(),
                "Legacy L2: ad_astra:moon executes cleanly");
        }

        // M3 check (without lens = 10t, with lens = 8t)
        {
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemEnergy fe = new MemEnergy(1_000_000L, 1_000_000L, 65536L);
            in.setStackInSlot(0, new ItemStack(Items.GLASS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.SPYGLASS, 1));
            runTicks(reg, SpaceMultiblockEngine.ID_SAIL_MILL, pos, "minecraft:overworld",
                store, in, cat, out, List.of(), List.of(), List.of(fe), 9); // 1 start + 8 work ticks
            check(countItem(out, Items.WHITE_BANNER) == 4 && fe.totalDrained == 8_000L,
                "Legacy M3: speed lens shortens batch from 10t to 8t (8,000 FE)");
        }
    }

    private static class MemMana implements SpaceMultiblockEngine.ManaPort {
        int amount;
        final int cap;
        MemMana(int amount, int cap) { this.amount = amount; this.cap = cap; }
        @Override public int getMana() { return amount; }
        @Override public int getMaxMana() { return cap; }
        @Override public int extractMana(int a, boolean sim) {
            int t = Math.min(amount, Math.max(0, a));
            if (!sim) amount -= t;
            return t;
        }
        @Override public int receiveMana(int a, boolean sim) {
            int space = Math.max(0, cap - amount);
            int add = Math.min(space, Math.max(0, a));
            if (!sim) amount += add;
            return add;
        }
        @Override public void markDirty() {}
    }

    private static void testSuite7_AuditP1FaultsAndP2(HolderLookup.Provider reg, BlockPos pos) {
        // 7a (P1-1): Source refund receiveSource lands 1200 then throws -> tick 1 LOCK_BROKEN, tick 2 STILL 1200 (never 2400)
        {
            SpaceMultiblockEngine.clearAllRecipes();
            MemStore store = new MemStore();
            store.tag.putInt(SpaceMultiblockEngine.NBT_REFUND_SOURCE, 1200);
            AtomicBoolean throwOnce = new AtomicBoolean(true);
            MemSource src0 = new MemSource(0, 10_000) {
                @Override public int receiveSource(int a, boolean sim) {
                    int got = super.receiveSource(a, sim);
                    if (!sim && throwOnce.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated receiveSource throw after landing 1200");
                    }
                    return got;
                }
            };
            MemSource src1 = new MemSource(0, 10_000);
            ItemStackHandler empty = new ItemStackHandler(1);

            int st1 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, store,
                List.of(empty), List.of(), List.of(empty), List.of(), List.of(src0, src1), List.of(), List.of(), false
            );
            int st2 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 1, store,
                List.of(empty), List.of(), List.of(empty), List.of(), List.of(src0, src1), List.of(), List.of(), false
            );
            check(st1 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && st2 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && SpaceMultiblockEngine.isLockBroken(store.tag),
                "P1-1a: Source refund throw after landing halts fail-closed on tick 1 & 2");
            check(src0.amount == 1200 && src1.amount == 0
                && !store.tag.contains(SpaceMultiblockEngine.NBT_REFUND_SOURCE),
                "P1-1a: Source stays exact 1200 across 2 ports & 2 ticks (NEVER 2400)");
        }

        // 7b (P1-1): Source refund succeeds, commit setCustomData throws -> WAL holds Unverified+Lock, tick 2 STILL 1200
        {
            SpaceMultiblockEngine.clearAllRecipes();
            MemStore store = new MemStore();
            store.tag.putInt(SpaceMultiblockEngine.NBT_REFUND_SOURCE, 1200);
            AtomicInteger writes = new AtomicInteger(0);
            store.onBeforeWrite = () -> {
                if (writes.incrementAndGet() == 2) {
                    throw new RuntimeException("simulated post-receiveSource commit persist failure");
                }
            };
            MemSource src = new MemSource(0, 10_000);
            ItemStackHandler empty = new ItemStackHandler(1);

            int st1 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, store,
                List.of(empty), List.of(), List.of(empty), List.of(), List.of(src), List.of(), List.of(), false
            );
            store.onBeforeWrite = null;
            int st2 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 1, store,
                List.of(empty), List.of(), List.of(empty), List.of(), List.of(src), List.of(), List.of(), false
            );
            check(st1 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && st2 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && src.amount == 1200 && !store.tag.contains(SpaceMultiblockEngine.NBT_REFUND_SOURCE)
                && store.tag.getInt(SpaceMultiblockEngine.NBT_UNVERIFIED_SOURCE) == 1200,
                "P1-1b: Post-receiveSource commit crash preserves WAL Unverified+Lock, tick 2 stays exact 1200");
        }

        // 7c (P1-1): Fluid & Mana refund throw after landing -> NO cross-port or next-tick replay
        {
            SpaceMultiblockEngine.clearAllRecipes();
            MemStore store = new MemStore();
            net.minecraft.nbt.ListTag fl = new net.minecraft.nbt.ListTag();
            fl.add(new FluidStack(Fluids.WATER, 540).saveOptional(reg));
            store.tag.put(SpaceMultiblockEngine.NBT_REFUND_FLUIDS, fl);
            AtomicBoolean fThrow = new AtomicBoolean(true);
            MemFluid fp0 = new MemFluid(FluidStack.EMPTY, 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) {
                    int got = super.fill(r, a);
                    if (a == IFluidHandler.FluidAction.EXECUTE && fThrow.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated fluid refund throw after landing 540");
                    }
                    return got;
                }
            };
            MemFluid fp1 = new MemFluid(FluidStack.EMPTY, 4_000);
            ItemStackHandler empty = new ItemStackHandler(1);
            int st1 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, store,
                List.of(empty), List.of(), List.of(empty), List.of(fp0, fp1), List.of(), List.of(), List.of(), false
            );
            int st2 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 1, store,
                List.of(empty), List.of(), List.of(empty), List.of(fp0, fp1), List.of(), List.of(), List.of(), false
            );
            check(st1 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && st2 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && fp0.fluid.getAmount() == 540 && fp1.fluid.isEmpty(),
                "P1-1c: Fluid refund throw after landing stops immediately (540 mB, port 1 empty, no tick-2 replay)");

            // Mana symmetry
            MemStore mStore = new MemStore();
            mStore.tag.putInt(SpaceMultiblockEngine.NBT_REFUND_MANA, 500);
            AtomicBoolean mThrow = new AtomicBoolean(true);
            MemMana mp0 = new MemMana(0, 5_000) {
                @Override public int receiveMana(int a, boolean sim) {
                    int got = super.receiveMana(a, sim);
                    if (!sim && mThrow.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated mana refund throw after landing 500");
                    }
                    return got;
                }
            };
            MemMana mp1 = new MemMana(0, 5_000);
            int ms1 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, mStore,
                List.of(empty), List.of(), List.of(empty), List.of(), List.of(), List.of(mp0, mp1), List.of(), false
            );
            int ms2 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 1, mStore,
                List.of(empty), List.of(), List.of(empty), List.of(), List.of(), List.of(mp0, mp1), List.of(), false
            );
            check(ms1 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && ms2 == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && mp0.amount == 500 && mp1.amount == 0,
                "P1-1c: Mana refund throw after landing stops immediately (500, port 1 empty, no tick-2 replay)");
        }

        // 7d (P1-2): Exact Audit L5 case — fluid 1080, source 2400; drain 540 ok, source drains 1200 then throws,
        // rollback fill(540) lands 540 then throws -> MUST stay 1080 fluid & 2400 source (NEVER 1620 / 1200)!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:p1_2/l5", SpaceMultiblockEngine.ID_BOOKWYRM_PRINT.toString(), null,
                List.of("minecraft:diamond|2", "minecraft:lapis_lazuli|2"), List.of("minecraft:book|1"),
                List.of("minecraft:water|540"), 1200, 0, List.of("minecraft:book|10"),
                64000L, 300, false, null, 300
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
            in.setStackInSlot(1, new ItemStack(Items.LAPIS_LAZULI, 2));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            AtomicBoolean fillThrow = new AtomicBoolean(true);
            MemFluid xp = new MemFluid(new FluidStack(Fluids.WATER, 1080), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) {
                    int got = super.fill(r, a);
                    if (a == IFluidHandler.FluidAction.EXECUTE && fillThrow.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated rollback fill(540) throw after landing");
                    }
                    return got;
                }
            };
            AtomicBoolean srcExtractThrow = new AtomicBoolean(true);
            MemSource src = new MemSource(2400, 10_000) {
                @Override public int extractSource(int a, boolean sim) {
                    int got = super.extractSource(a, sim);
                    if (!sim && srcExtractThrow.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated extractSource(1200) throw after draining");
                    }
                    return got;
                }
            };
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 131072L);

            int st = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(xp), List.of(src), List.of(), List.of(fe), false
            );
            check(st == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && SpaceMultiblockEngine.isLockBroken(store.tag),
                "P1-2: L5 extract+rollback crash halts at STATUS_LOCK_BROKEN");
            check(xp.fluid.getAmount() == 1080 && src.amount == 2400
                && countItem(in, Items.DIAMOND) == 2 && countItem(in, Items.LAPIS_LAZULI) == 2
                && countItem(cat, Items.BOOK) == 1,
                "P1-2: Exact conservation — fluid=1080 (NEVER 1620), source=2400 (NEVER 1200), items & keep intact");
        }

        // 7e (P1-3): L5 start — 1st setCustomData throws (zero consumption) AND 2nd setCustomData throws (full rollback / settleRemoval recovery)
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:p1_3/l5", SpaceMultiblockEngine.ID_BOOKWYRM_PRINT.toString(), null,
                List.of("minecraft:diamond|2", "minecraft:lapis_lazuli|2"), List.of("minecraft:book|1"),
                List.of("minecraft:water|540"), 1200, 0, List.of("minecraft:book|10"),
                64000L, 300, false, null, 300
            );
            // Subcase A: 1st setCustomData throws (pre-flight staging WAL) -> ZERO consumption!
            MemStore storeA = new MemStore();
            AtomicBoolean throw1 = new AtomicBoolean(true);
            storeA.onBeforeWrite = () -> {
                if (throw1.compareAndSet(true, false)) {
                    throw new RuntimeException("simulated 1st setCustomData throw before write");
                }
            };
            ItemStackHandler inA = new ItemStackHandler(9);
            ItemStackHandler catA = new ItemStackHandler(1);
            ItemStackHandler outA = new ItemStackHandler(9);
            inA.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
            inA.setStackInSlot(1, new ItemStack(Items.LAPIS_LAZULI, 2));
            catA.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid xpA = new MemFluid(new FluidStack(Fluids.WATER, 540), 4_000);
            MemSource srcA = new MemSource(1200, 10_000);
            MemEnergy feA = new MemEnergy(100_000_000L, 100_000_000L, 131072L);

            int stA = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, storeA,
                List.of(inA), List.of(catA), List.of(outA), List.of(xpA), List.of(srcA), List.of(), List.of(feA), false
            );
            check(stA == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && countItem(inA, Items.DIAMOND) == 2 && countItem(inA, Items.LAPIS_LAZULI) == 2
                && countItem(catA, Items.BOOK) == 1 && xpA.fluid.getAmount() == 540 && srcA.amount == 1200,
                "P1-3a: 1st setCustomData throw aborts pre-flight with ZERO material evaporation");

            // Subcase B: 2nd setCustomData (commitStartedJob) throws after extraction -> full deterministic rollback!
            MemStore storeB = new MemStore();
            AtomicInteger wB = new AtomicInteger(0);
            storeB.onBeforeWrite = () -> {
                if (wB.incrementAndGet() == 2) {
                    throw new RuntimeException("simulated commitStartedJob setCustomData throw");
                }
            };
            ItemStackHandler inB = new ItemStackHandler(9);
            ItemStackHandler catB = new ItemStackHandler(1);
            ItemStackHandler outB = new ItemStackHandler(9);
            inB.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
            inB.setStackInSlot(1, new ItemStack(Items.LAPIS_LAZULI, 2));
            catB.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid xpB = new MemFluid(new FluidStack(Fluids.WATER, 540), 4_000);
            MemSource srcB = new MemSource(1200, 10_000);
            MemEnergy feB = new MemEnergy(100_000_000L, 100_000_000L, 131072L);

            int stB = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, storeB,
                List.of(inB), List.of(catB), List.of(outB), List.of(xpB), List.of(srcB), List.of(), List.of(feB), false
            );
            check(stB == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && SpaceMultiblockEngine.isLockBroken(storeB.tag)
                && countItem(inB, Items.DIAMOND) == 2 && countItem(inB, Items.LAPIS_LAZULI) == 2
                && countItem(catB, Items.BOOK) == 1 && xpB.fluid.getAmount() == 540 && srcB.amount == 1200,
                "P1-3b: commitStartedJob throw rolls back ALL inputs, keep, fluid, and source with ZERO loss");

            // Subcase C: 2nd setCustomData throws AND input/catalyst slots reject re-insert -> verified refunds saved & settleRemoval returns ALL items!
            MemStore storeC = new MemStore();
            AtomicInteger wC = new AtomicInteger(0);
            storeC.onBeforeWrite = () -> {
                if (wC.incrementAndGet() == 2) {
                    throw new RuntimeException("simulated commitStartedJob throw with full rollback hatches");
                }
            };
            ItemStackHandler inC = new ItemStackHandler(2) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler catC = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            inC.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
            inC.setStackInSlot(1, new ItemStack(Items.LAPIS_LAZULI, 2));
            catC.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid xpC = new MemFluid(new FluidStack(Fluids.WATER, 540), 4_000);
            MemSource srcC = new MemSource(1200, 10_000);
            int stC = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_BOOKWYRM_PRINT, pos, "minecraft:overworld", 0, storeC,
                List.of(inC), List.of(catC), List.of(outB), List.of(xpC), List.of(srcC), List.of(), List.of(feB), false
            );
            SpaceMultiblockEngine.RemovalDrops dropsC = SpaceMultiblockEngine.settleRemoval(reg, storeC, pos);
            int dropDia = 0, dropLap = 0, dropBook = 0;
            for (ItemStack d : dropsC.verifiedDrops()) {
                if (d.is(Items.DIAMOND)) dropDia += d.getCount();
                if (d.is(Items.LAPIS_LAZULI)) dropLap += d.getCount();
                if (d.is(Items.BOOK)) dropBook += d.getCount();
            }
            check(stC == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && dropDia == 2 && dropLap == 2 && dropBook == 1
                && xpC.fluid.getAmount() == 540 && srcC.amount == 1200,
                "P1-3c: Blocked rollback persists verified refunds -> settleRemoval recovers exact 2+2+1 items (ZERO black hole)");
        }

        // 7f (P1-4): T1 192,000 FE/t x 240 — markDirty throw, post-drain setCustomData throw, and multi-port partial drain throw -> ZERO double-charge!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:p1_4/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:iron_block|1"),
                List.of("minecraft:lava|500"), 0, 0, List.of("minecraft:iron_block|8", "minecraft:coal|2"),
                192000L, 240, false, null, 240
            );
            // Subcase A: 1st work tick EnergyPort.markDirty() throws
            MemStore storeA = new MemStore();
            ItemStackHandler inA = new ItemStackHandler(9);
            ItemStackHandler catA = new ItemStackHandler(1);
            ItemStackHandler outA = new ItemStackHandler(9);
            inA.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catA.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 1));
            MemFluid oilA = new MemFluid(new FluidStack(Fluids.LAVA, 500), 4_000);
            AtomicBoolean mdThrow = new AtomicBoolean(true);
            MemEnergy feA = new MemEnergy(100_000_000L, 100_000_000L, 262144L) {
                @Override public void markDirty() {
                    if (mdThrow.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated EnergyPort.markDirty boom on tick 1");
                    }
                }
            };
            // Tick 0 starts batch
            int startA = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, storeA,
                List.of(inA), List.of(catA), List.of(outA), List.of(oilA), List.of(), List.of(), List.of(feA), false
            );
            // Tick 1 hits markDirty() throw — must NOT throw out of tickEngine!
            int faultA = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, storeA,
                List.of(inA), List.of(catA), List.of(outA), List.of(oilA), List.of(), List.of(), List.of(feA), false
            );
            long fePaidAfterFault = storeA.tag.getCompound(SpaceMultiblockEngine.NBT_JOB).getLong("FePaid");
            int lockedA = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 2, storeA,
                List.of(inA), List.of(catA), List.of(outA), List.of(oilA), List.of(), List.of(), List.of(feA), false
            );
            check(startA == SpaceMultiblockEngine.STATUS_RUNNING
                && faultA == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && lockedA == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && fePaidAfterFault == 192_000L && feA.totalDrained == 192_000L,
                "P1-4a: markDirty throw caught inside tickEngine, persists FePaid=192,000 and locks");
            // Simulate admin clearing lock and running to completion -> total FE MUST equal exact 46,080,000!
            storeA.tag.remove(SpaceMultiblockEngine.NBT_LOCK_BROKEN);
            runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                storeA, inA, catA, outA, List.of(oilA), List.of(), List.of(feA), 245);
            check(feA.totalDrained == 46_080_000L && countItem(outA, Items.IRON_BLOCK) == 8 && countItem(catA, Items.IRON_BLOCK) == 1,
                "P1-4a: Resumed T1 pays exact 46,080,000 FE total (NEVER 46,272,000)");

            // Subcase B: post-drain setCustomData throws on 1st write of work tick
            MemStore storeB = new MemStore();
            ItemStackHandler inB = new ItemStackHandler(9);
            ItemStackHandler catB = new ItemStackHandler(1);
            ItemStackHandler outB = new ItemStackHandler(9);
            inB.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catB.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 1));
            MemFluid oilB = new MemFluid(new FluidStack(Fluids.LAVA, 500), 4_000);
            MemEnergy feB = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, storeB,
                List.of(inB), List.of(catB), List.of(outB), List.of(oilB), List.of(), List.of(), List.of(feB), false
            );
            // Write #1 of tick 1 is PendingFeTick WAL (succeeds), write #2 is commitFeTickJob (throws once!)
            AtomicInteger writeB = new AtomicInteger(0);
            storeB.onBeforeWrite = () -> {
                if (writeB.incrementAndGet() == 2) {
                    throw new RuntimeException("simulated post-drain setCustomData failure");
                }
            };
            int faultB = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, storeB,
                List.of(inB), List.of(catB), List.of(outB), List.of(oilB), List.of(), List.of(), List.of(feB), false
            );
            int nextB = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 2, storeB,
                List.of(inB), List.of(catB), List.of(outB), List.of(oilB), List.of(), List.of(), List.of(feB), false
            );
            check(faultB == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && nextB == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && storeB.tag.getCompound(SpaceMultiblockEngine.NBT_JOB).getLong("FePaid") == 192_000L
                && feB.totalDrained == 192_000L,
                "P1-4b: Post-drain setCustomData throw caught, FePaid=192,000 persisted & locked (no double-charge)");

            // Subcase C: Multi-port partial drain — port 0 drains 96k cleanly, port 1 drains 96k then throws in extractEnergy
            MemStore storeC = new MemStore();
            ItemStackHandler inC = new ItemStackHandler(9);
            ItemStackHandler catC = new ItemStackHandler(1);
            ItemStackHandler outC = new ItemStackHandler(9);
            inC.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catC.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 1));
            MemFluid oilC = new MemFluid(new FluidStack(Fluids.LAVA, 500), 4_000);
            MemEnergy feP0 = new MemEnergy(10_000_000L, 10_000_000L, 96_000L);
            AtomicBoolean p1Throw = new AtomicBoolean(true);
            MemEnergy feP1 = new MemEnergy(10_000_000L, 10_000_000L, 96_000L) {
                @Override public long extractEnergy(long maxExtract, boolean sim) {
                    long got = super.extractEnergy(maxExtract, sim);
                    if (!sim && p1Throw.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated port-1 extractEnergy throw after draining 96k");
                    }
                    return got;
                }
            };
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, storeC,
                List.of(inC), List.of(catC), List.of(outC), List.of(oilC), List.of(), List.of(), List.of(feP0, feP1), false
            );
            int faultC = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, storeC,
                List.of(inC), List.of(catC), List.of(outC), List.of(oilC), List.of(), List.of(), List.of(feP0, feP1), false
            );
            check(faultC == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && storeC.tag.getCompound(SpaceMultiblockEngine.NBT_JOB).getLong("FePaid") == 192_000L
                && (feP0.totalDrained + feP1.totalDrained) == 192_000L,
                "P1-4c: Multi-port partial drain + port-1 crash reconciles exact 96k+96k=192k FE and locks");
        }

        // 7g (P2-1): Separate STATUS_KEEP_RETURN_BLOCKED vs STATUS_OUTPUT_FULL + Idle Anti-Flicker on throttleIdleScan=true
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:p2_1/keep_block", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("minecraft:coal|1"), List.of("minecraft:diamond|1"),
                List.of(), 0, 0, List.of("minecraft:emerald|1"),
                1000L, 2, false, null, 2
            );
            MemStore store = new MemStore();
            ItemStackHandler in = new ItemStackHandler(1);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            MemEnergy lowFe = new MemEnergy(100L, 10_000L, 100L);
            in.setStackInSlot(0, new ItemStack(Items.COAL, 1));
            cat.setStackInSlot(0, new ItemStack(Items.DIAMOND, 1));

            // Anti-flicker: ticks 0..4 with throttleIdleScan=true MUST stay STATUS_POWER_PAUSED on every single tick!
            boolean noFlicker = true;
            for (int t = 0; t < 5; t++) {
                int st = SpaceMultiblockEngine.tickEngine(
                    reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", t, store,
                    List.of(in), List.of(cat), List.of(out), List.of(), List.of(), List.of(), List.of(lowFe), true
                );
                if (st != SpaceMultiblockEngine.STATUS_POWER_PAUSED) noFlicker = false;
            }
            check(noFlicker, "P2-1: Idle diagnostic preserves STATUS_POWER_PAUSED across ticks 0..4 (zero flicker)");

            // Now give full power, start job, fill BOTH cat & input slots mid-run while output is EMPTY -> STATUS_KEEP_RETURN_BLOCKED!
            MemEnergy okFe = new MemEnergy(100_000L, 100_000L, 10_000L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 5, store,
                List.of(in), List.of(cat), List.of(out), List.of(), List.of(), List.of(), List.of(okFe), true
            );
            in.setStackInSlot(0, new ItemStack(Items.STONE, 64));
            cat.setStackInSlot(0, new ItemStack(Items.STONE, 64));
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 6, store,
                List.of(in), List.of(cat), List.of(out), List.of(), List.of(), List.of(), List.of(okFe), true
            );
            int stKeepBlocked = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 7, store,
                List.of(in), List.of(cat), List.of(out), List.of(), List.of(), List.of(), List.of(okFe), true
            );
            check(stKeepBlocked == SpaceMultiblockEngine.STATUS_KEEP_RETURN_BLOCKED
                && stKeepBlocked != SpaceMultiblockEngine.STATUS_OUTPUT_FULL,
                "P2-1: Empty output hatch + blocked sample/input slots reports STATUS_KEEP_RETURN_BLOCKED (not OUTPUT_FULL)");
        }

        // 7h (P2-1): Direct production PART_CACHE path (getOrCollectParts) — lightweight identity hit, same-pos BE swap, removed hatch, unloaded chunk, unform
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            SpaceMultiblockEngine.MachineKey mk = new SpaceMultiblockEngine.MachineKey("minecraft:overworld", pos);
            Object ctrl = new Object();
            Object ctrlBe = new Object();
            Object partObj = new Object();
            Object[] hatchBeRef = new Object[]{ new Object() };
            Object[] liveMachineRef = new Object[]{ partObj };
            ItemStackHandler[] inHandlerRef = new ItemStackHandler[]{ new ItemStackHandler(9) };
            AtomicBoolean formedRef = new AtomicBoolean(true);
            AtomicBoolean loadedRef = new AtomicBoolean(true);
            AtomicBoolean removedRef = new AtomicBoolean(false);
            AtomicInteger capBuildCalls = new AtomicInteger(0);
            AtomicInteger ctrlPortCalls = new AtomicInteger(0);

            SpaceMultiblockEngine.MultiblockPartSource src = new SpaceMultiblockEngine.MultiblockPartSource() {
                @Override public Object controllerIdentity() { return ctrl; }
                @Override public boolean isFormed() { return formedRef.get(); }
                @Override public boolean isControllerValid() { return true; }
                @Override public boolean isControllerChunkLoaded() { return true; }
                @Override public Object liveControllerBlockEntity() { return ctrlBe; }
                @Override public Object liveControllerMachine() { return ctrl; }
                @Override public void appendControllerPorts(List<net.neoforged.neoforge.items.IItemHandler> c, List<SpaceMultiblockEngine.EnergyPort> e) {
                    ctrlPortCalls.incrementAndGet();
                }
                @Override public List<SpaceMultiblockEngine.PartIdentitySnapshot> inspectPartIdentities() {
                    return List.of(new SpaceMultiblockEngine.PartIdentitySnapshot(
                        partObj, pos.north(), true, true, loadedRef.get(), hatchBeRef[0], removedRef.get(), liveMachineRef[0]
                    ));
                }
                @Override public SpaceMultiblockEngine.PartCapabilityBundle buildPartCapabilities(SpaceMultiblockEngine.PartIdentitySnapshot id) {
                    capBuildCalls.incrementAndGet();
                    return new SpaceMultiblockEngine.PartCapabilityBundle(inHandlerRef[0], null, null, null, null, null);
                }
            };

            SpaceMultiblockEngine.CollectedParts c1 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            SpaceMultiblockEngine.CollectedParts c2 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(c1 == c2 && c1.allPartsValid() && ctrlPortCalls.get() == 1 && capBuildCalls.get() == 1
                && SpaceMultiblockEngine.getPartCacheSize() == 1,
                "Production PART_CACHE: hit reuses exact CollectedParts instance with ZERO capability wrapper rebuilds");

            // Same-coordinate hatch replacement (new BE + new matching machine) -> MUST rebuild!
            hatchBeRef[0] = new Object();
            ItemStackHandler newHandler = new ItemStackHandler(9);
            inHandlerRef[0] = newHandler;
            SpaceMultiblockEngine.CollectedParts c3 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(c3 != c1 && c3.allPartsValid() && c3.itemInputs().get(0) == newHandler
                && ctrlPortCalls.get() == 2 && capBuildCalls.get() == 2,
                "Production PART_CACHE: same-pos BlockEntity swap immediately invalidates & rebuilds with new hatch");

            // Removed hatch -> invalidates, allPartsValid=false, evicted from PART_CACHE
            removedRef.set(true);
            SpaceMultiblockEngine.CollectedParts c4 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(!c4.allPartsValid() && c4.itemInputs().isEmpty() && SpaceMultiblockEngine.getPartCacheSize() == 0,
                "Production PART_CACHE: removed hatch immediately evicts cache and excludes dead port");

            // Restore hatch, then simulate chunk unload -> allPartsValid=false & evicted
            removedRef.set(false);
            SpaceMultiblockEngine.CollectedParts c5 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(c5.allPartsValid() && SpaceMultiblockEngine.getPartCacheSize() == 1,
                "Production PART_CACHE: re-caches cleanly once hatch is live again");
            loadedRef.set(false);
            SpaceMultiblockEngine.CollectedParts c6 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(!c6.allPartsValid() && SpaceMultiblockEngine.getPartCacheSize() == 0,
                "Production PART_CACHE: unloaded hatch chunk immediately evicts cache and signals unsafe pause");

            // Unformed controller -> clears cache
            loadedRef.set(true);
            SpaceMultiblockEngine.getOrCollectParts(mk, src);
            formedRef.set(false);
            SpaceMultiblockEngine.CollectedParts c7 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(!c7.allPartsValid() && SpaceMultiblockEngine.getPartCacheSize() == 0,
                "Production PART_CACHE: unformed controller clears cached entry");
        }
    }

    private static void testSuite8_AuditRound2P1(HolderLookup.Provider reg, BlockPos pos) {
        // 8a (P1-1a): commitStartedJob succeeds setCustomData then markDirty() throws once -> Job already landed,
        // ZERO refund to hatches, settleRemoval drops exact 1 keep book (NEVER 2)!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r2_p1_1/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8", "minecraft:coal|2"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore();
            AtomicInteger mdCount = new AtomicInteger(0);
            store.onMarkDirty = () -> {
                if (mdCount.incrementAndGet() == 2) {
                    throw new RuntimeException("simulated 2nd markDirty throw after commitStartedJob");
                }
            };
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            int st = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
            check(st == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && SpaceMultiblockEngine.isLockBroken(store.tag)
                && countItem(in, Items.OAK_PLANKS) == 0 && countItem(cat, Items.BOOK) == 0 && water.fluid.isEmpty(),
                "R2 P1-1a: markDirty throw after commit locks committed Job WITHOUT refunding hatches");
            SpaceMultiblockEngine.RemovalDrops drops = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            int dropBooks = 0;
            for (ItemStack d : drops.verifiedDrops()) if (d.is(Items.BOOK)) dropBooks += d.getCount();
            check(dropBooks == 1 && countItem(cat, Items.BOOK) + dropBooks == 1,
                "R2 P1-1a: settleRemoval drops exact 1 escrowed keep book (total books == 1, NEVER 2)");
        }

        // 8b (P1-1b): commitStartedJob setCustomData applies super then throws once -> Job already landed, ZERO double keep!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r2_p1_1b/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8", "minecraft:coal|2"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore();
            AtomicInteger afterCount = new AtomicInteger(0);
            store.onAfterWrite = () -> {
                if (afterCount.incrementAndGet() == 2) {
                    throw new RuntimeException("simulated setCustomData throw AFTER super applied");
                }
            };
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            int st = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
            SpaceMultiblockEngine.RemovalDrops drops = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            int dropBooks = 0;
            for (ItemStack d : drops.verifiedDrops()) if (d.is(Items.BOOK)) dropBooks += d.getCount();
            check(st == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && countItem(cat, Items.BOOK) == 0 && dropBooks == 1,
                "R2 P1-1b: setCustomData super-then-throw keeps Job & refunds mutually exclusive (total books == 1, NEVER 2)");
        }

        // 8c (P1-2a): staging succeeds, then store persistently denies ALL writes AND item+cat hatches reject re-insert
        // cleanly (with custom components preserved!) -> fault clears, settleRemoval recovers exact 8 planks + 1 book with components!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r2_p1_2/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8", "minecraft:coal|2"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore();
            AtomicInteger writeIdx = new AtomicInteger(0);
            store.onBeforeWrite = () -> {
                if (writeIdx.incrementAndGet() >= 2) {
                    throw new RuntimeException("simulated persistent write-deny after staging");
                }
            };
            ItemStackHandler in = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler cat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            ItemStack namedPlanks = new ItemStack(Items.OAK_PLANKS, 8);
            namedPlanks.set(DataComponents.CUSTOM_NAME, Component.literal("AlloyBatch#42"));
            ItemStack namedBook = new ItemStack(Items.BOOK, 1);
            namedBook.set(DataComponents.CUSTOM_NAME, Component.literal("MasterPlateBlueprint"));
            in.setStackInSlot(0, namedPlanks);
            cat.setStackInSlot(0, namedBook);
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            int st = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
            // Fault recovers, break machine immediately
            store.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops drops = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            int gotPlanks = 0, gotBooks = 0;
            boolean plankCompOk = false, bookCompOk = false;
            for (ItemStack d : drops.verifiedDrops()) {
                if (d.is(Items.OAK_PLANKS)) {
                    gotPlanks += d.getCount();
                    Component nm = d.get(DataComponents.CUSTOM_NAME);
                    if (nm != null && nm.getString().equals("AlloyBatch#42")) plankCompOk = true;
                }
                if (d.is(Items.BOOK)) {
                    gotBooks += d.getCount();
                    Component nm = d.get(DataComponents.CUSTOM_NAME);
                    if (nm != null && nm.getString().equals("MasterPlateBlueprint")) bookCompOk = true;
                }
            }
            check(st == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && gotPlanks == 8 && gotBooks == 1
                && plankCompOk && bookCompOk && drops.skippedUnverifiedCount() == 0 && water.fluid.getAmount() == 500,
                "R2 P1-2a: Persistent write-deny + hatch rejection preserves exact 8+1 stacks with full components in verifiedDrops (skippedUnverified=0)");
        }

        // 8d (P1-2b): Strict separation — iron cleanly rejected (confirmed unreturned -> verifiedDrops) vs book throws+readBack crash (uncertain -> skippedUnverified=1)
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r2_p1_2b/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of(), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore();
            AtomicInteger writeIdx = new AtomicInteger(0);
            store.onBeforeWrite = () -> {
                if (writeIdx.incrementAndGet() >= 2) {
                    throw new RuntimeException("simulated persistent write-deny");
                }
            };
            ItemStackHandler in = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            AtomicInteger catReadFail = new AtomicInteger(0);
            ItemStackHandler cat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    catReadFail.set(1);
                    throw new RuntimeException("simulated catalyst rollback crash");
                }
                @Override public ItemStack getStackInSlot(int slot) {
                    if (catReadFail.compareAndSet(1, 0)) throw new RuntimeException("simulated read-back crash");
                    return super.getStackInSlot(slot);
                }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(), List.of(), List.of(), List.of(fe), false
            );
            store.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops drops = SpaceMultiblockEngine.settleRemoval(reg, store, pos);
            int gotPlanks = 0, gotBooks = 0;
            for (ItemStack d : drops.verifiedDrops()) {
                if (d.is(Items.OAK_PLANKS)) gotPlanks += d.getCount();
                if (d.is(Items.BOOK)) gotBooks += d.getCount();
            }
            check(gotPlanks == 8 && gotBooks == 0 && drops.skippedUnverifiedCount() == 1,
                "R2 P1-2b: Confirmed unreturned (8 planks -> verifiedDrops) strictly separated from uncertain (book -> skippedUnverified=1)");
        }

        // 8e (P1-3): Cross-dimension same-BlockPos settleRemoval NEVER clears overworld memory lock + pre-unload flush persists FePaid=192k & lock -> total FE exact 46,080,000!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r2_p1_3/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8", "minecraft:coal|2"),
                192000L, 240, false, null, 240
            );
            MemStore overworldStore = new MemStore("minecraft:overworld");
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            // Tick 0: start T1 cleanly
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, overworldStore,
                List.of(in), List.of(cat), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
            // Tick 1: PendingFeTick WAL (write #1) succeeds, 192,000 FE drained, then ALL subsequent writes fail!
            AtomicInteger wOutage = new AtomicInteger(0);
            overworldStore.onBeforeWrite = () -> {
                if (wOutage.incrementAndGet() >= 2) {
                    throw new RuntimeException("simulated total storage outage after PendingFeTick WAL");
                }
            };
            int stFault = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, overworldStore,
                List.of(in), List.of(cat), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
            check(stFault == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && fe.totalDrained == 192_000L
                && SpaceMultiblockEngine.isRuntimeLocked("minecraft:overworld", pos),
                "R2 P1-3: Total storage outage after 192k drain engages overworld runtime lock & fault journal");

            // Another empty store in THE NETHER at the EXACT SAME BlockPos calls settleRemoval!
            MemStore netherStore = new MemStore("minecraft:the_nether");
            SpaceMultiblockEngine.settleRemoval(reg, netherStore, "minecraft:the_nether", pos);
            check(SpaceMultiblockEngine.isRuntimeLocked("minecraft:overworld", pos),
                "R2 P1-3: Nether settleRemoval at same BlockPos NEVER clears Overworld runtime lock");

            // Storage recovers! Pre-unload chunk flush MUST persist FePaid=192,000 + LockBroken into overworldStore NBT!
            overworldStore.onBeforeWrite = null;
            int flushed = SpaceMultiblockEngine.flushPendingFaultsForChunk(
                "minecraft:overworld", new net.minecraft.world.level.ChunkPos(pos)
            );
            check(flushed == 1 && SpaceMultiblockEngine.isLockBroken(overworldStore.tag)
                && overworldStore.tag.getCompound(SpaceMultiblockEngine.NBT_JOB).getLong("FePaid") == 192_000L,
                "R2 P1-3: Pre-unload chunk flush persists exact FePaid=192,000 + LockBroken into Overworld NBT");

            // Even if admin clears lock and resumes to completion, total FE is exact 46,080,000 (NEVER 46,272,000)!
            overworldStore.tag.remove(SpaceMultiblockEngine.NBT_LOCK_BROKEN);
            runTicks(reg, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld",
                overworldStore, in, cat, out, List.of(water), List.of(), List.of(fe), 245);
            check(fe.totalDrained == 46_080_000L && countItem(out, Items.IRON_BLOCK) == 8 && countItem(cat, Items.BOOK) == 1,
                "R2 P1-3: Resumed T1 after cross-dim isolation + pre-unload flush pays exact 46,080,000 FE (NEVER 46,272,000)");
        }
    }

    private static void testSuite9_AuditRound3P1AndP2(HolderLookup.Provider reg, BlockPos pos) {
        // 9a (P1-1): Idempotent AppliedFaultTxIds — (i) post-assign throw / markDirty throw on 3rd write,
        // and (ii) 3 consecutive markDirty throws on tryFlushFaultJournal + 4th tick recovery (with water tank rejecting)
        // -> exact 8 planks + 1 book + 1x 500 mB water (NEVER 16/2, 32/4, or 1000 mB)!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r3_p1_1/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );

            // Subcase 9a-i: 1st staging ok, 2nd commitStartedJob throws BEFORE write, 3rd rollback write assigns then throws!
            MemStore s1 = new MemStore();
            AtomicInteger wBefore1 = new AtomicInteger(0);
            AtomicInteger wAfter1 = new AtomicInteger(0);
            s1.onBeforeWrite = () -> {
                if (wBefore1.incrementAndGet() == 2) throw new RuntimeException("commitStartedJob pre-write throw");
            };
            s1.onAfterWrite = () -> {
                if (wAfter1.incrementAndGet() == 2) throw new RuntimeException("rollback setCustomData post-assign throw");
            };
            ItemStackHandler rejIn = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler rejCat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            rejIn.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            rejCat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid rejWater = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) { return 0; }
            };
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, s1,
                List.of(rejIn), List.of(rejCat), List.of(out), List.of(rejWater), List.of(), List.of(), List.of(fe), false
            );
            s1.onBeforeWrite = null;
            s1.onAfterWrite = null;
            SpaceMultiblockEngine.RemovalDrops d1 = SpaceMultiblockEngine.settleRemoval(reg, s1, pos);
            int p1 = 0, b1 = 0;
            for (ItemStack st : d1.verifiedDrops()) {
                if (st.is(Items.OAK_PLANKS)) p1 += st.getCount();
                if (st.is(Items.BOOK)) b1 += st.getCount();
            }
            int waterMb1 = 0;
            for (FluidStack fs : d1.unreturnedFluids()) waterMb1 += fs.getAmount();
            check(!d1.settlementFailed() && p1 == 8 && b1 == 1 && d1.unreturnedFluids().size() == 1 && waterMb1 == 500,
                "R3 P1-1a: Rollback post-assign throw is idempotent via AppliedFaultTxIds (exact 8 planks, 1 book, 1x 500mB water)");

            // Subcase 9a-ii: Persistent write-deny forms memory journal; on tick 1 setCustomData writes AppliedFaultTxIds
            // then markDirty throws once AND catch read-back throws once -> journal stays in memory until tick 2,
            // where tick 2..4 detect txId already present in AppliedFaultTxIds and skip re-writing (exact mdFails == 1)!
            AtomicInteger mdFails = new AtomicInteger(0);
            AtomicBoolean blockCatchReadBack = new AtomicBoolean(false);
            MemStore s2 = new MemStore() {
                @Override public CompoundTag getCustomData() {
                    if (blockCatchReadBack.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated post-markDirty catch read-back failure");
                    }
                    return super.getCustomData();
                }
            };
            AtomicInteger wBefore2 = new AtomicInteger(0);
            s2.onBeforeWrite = () -> {
                if (wBefore2.incrementAndGet() >= 2) throw new RuntimeException("initial persistent write-deny");
            };
            ItemStackHandler rejIn2 = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler rejCat2 = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            rejIn2.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            rejCat2.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid rejWater2 = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) { return 0; }
            };
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, s2,
                List.of(rejIn2), List.of(rejCat2), List.of(out), List.of(rejWater2), List.of(), List.of(), List.of(fe), false
            );
            // Tick 1: setCustomData writes AppliedFaultTxIds, then markDirty fails (#1) + catch read-back fails -> journal kept.
            // Ticks 2..4: tryFlushFaultJournal sees txId already in AppliedFaultTxIds -> skips re-write cleanly (mdFails stays 1).
            s2.onBeforeWrite = null;
            s2.onMarkDirty = () -> {
                int n = mdFails.incrementAndGet();
                if (n == 1) {
                    blockCatchReadBack.set(true);
                    throw new RuntimeException("simulated markDirty failure #1");
                }
            };
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, s2,
                List.of(rejIn2), List.of(rejCat2), List.of(out), List.of(rejWater2), List.of(), List.of(), List.of(fe), false
            );
            for (int t = 2; t <= 4; t++) {
                SpaceMultiblockEngine.tickEngine(
                    reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", t, s2,
                    List.of(rejIn2), List.of(rejCat2), List.of(out), List.of(rejWater2), List.of(), List.of(), List.of(fe), false
                );
            }
            s2.onMarkDirty = null;
            blockCatchReadBack.set(false);
            List<FluidStack> persistedFluids = SpaceMultiblockEngine.readFluidListField(reg, s2.tag, SpaceMultiblockEngine.NBT_REFUND_FLUIDS);
            SpaceMultiblockEngine.RemovalDrops d2 = SpaceMultiblockEngine.settleRemoval(reg, s2, pos);
            int p2 = 0, b2 = 0;
            for (ItemStack st : d2.verifiedDrops()) {
                if (st.is(Items.OAK_PLANKS)) p2 += st.getCount();
                if (st.is(Items.BOOK)) b2 += st.getCount();
            }
            int waterMb2 = 0;
            for (FluidStack fs : d2.unreturnedFluids()) waterMb2 += fs.getAmount();
            check(mdFails.get() == 1 && persistedFluids.size() == 1 && p2 == 8 && b2 == 1
                && d2.unreturnedFluids().size() == 1 && waterMb2 == 500,
                "R3 P1-1b: Post-assign markDirty failure + catch read-back failure followed by retry ticks 2..4 skips AppliedFaultTxIds with exact 8 planks, 1 book, 1x 500mB water (mdFails=1, zero re-write)");
        }

        // 9b (P1-2): settleRemoval during ongoing write-deny NEVER deletes memory journal or runtime lock;
        // retry after recovery recovers 100% of 8 planks + 1 book + 500 mB water receipt, AND cancelable break is blocked!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r3_p1_2/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore();
            AtomicInteger wCnt = new AtomicInteger(0);
            store.onBeforeWrite = () -> {
                if (wCnt.incrementAndGet() >= 2) throw new RuntimeException("ongoing persistent write-deny");
            };
            ItemStackHandler rejIn = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler rejCat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            rejIn.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            rejCat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid rejWater = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) { return 0; }
            };
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(rejIn), List.of(rejCat), List.of(out), List.of(rejWater), List.of(), List.of(), List.of(fe), false
            );

            // Cancelable break guard MUST block breaking while memory fault journal / fluid refund exists!
            check(SpaceMultiblockEngine.shouldBlockCancelableBreak(reg, store, "minecraft:overworld", pos),
                "R3 P1-2a: shouldBlockCancelableBreak blocks break while in-memory fluid refund & fault journal exist");

            // Calling settleRemoval while store STILL rejects writes MUST NOT throw, MUST NOT clear memory journal or runtime lock!
            SpaceMultiblockEngine.RemovalDrops failedDrop = SpaceMultiblockEngine.settleRemoval(reg, store, "minecraft:overworld", pos);
            check(failedDrop.settlementFailed() && failedDrop.verifiedDrops().isEmpty()
                && SpaceMultiblockEngine.isRuntimeLocked("minecraft:overworld", pos),
                "R3 P1-2b: Failed settleRemoval preserves memory journal & runtime lock (no uncaught exception, no state wipe)");

            // Storage recovers! Retry settleRemoval immediately (without any tick!) -> 8 planks + 1 book + 500 mB water receipt!
            store.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops okDrop = SpaceMultiblockEngine.settleRemoval(reg, store, "minecraft:overworld", pos);
            int p = 0, b = 0, wMb = 0;
            for (ItemStack st : okDrop.verifiedDrops()) {
                if (st.is(Items.OAK_PLANKS)) p += st.getCount();
                if (st.is(Items.BOOK)) b += st.getCount();
            }
            for (FluidStack fs : okDrop.unreturnedFluids()) wMb += fs.getAmount();
            check(!okDrop.settlementFailed() && p == 8 && b == 1 && wMb == 500 && okDrop.skippedUnverifiedCount() == 0
                && !SpaceMultiblockEngine.isRuntimeLocked("minecraft:overworld", pos),
                "R3 P1-2c: Retry settleRemoval after recovery yields exact 8 planks + 1 book + 500mB unreturned water receipt");
        }

        // 9c (P1-3): Pre-drain PendingFeTick WAL — (i) write #1 fail -> 0 FE drained;
        // (ii) write #1 ok, 192k drained, write #2+ fail, chunk flush FAILS (flush=0, failed entry kept in memory!),
        // AND simulated hard reload (clear memory + rebuild Store from old NBT) STILL locks at STATUS_LOCK_BROKEN with 0 extra FE!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r3_p1_3/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            // Subcase 9c-i: pre-drain WAL write #1 fails -> 0 FE drained!
            MemStore sPre = new MemStore();
            ItemStackHandler in0 = new ItemStackHandler(9);
            ItemStackHandler cat0 = new ItemStackHandler(1);
            ItemStackHandler out0 = new ItemStackHandler(9);
            in0.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat0.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid water0 = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe0 = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, sPre,
                List.of(in0), List.of(cat0), List.of(out0), List.of(water0), List.of(), List.of(), List.of(fe0), false
            );
            sPre.onBeforeWrite = () -> { throw new RuntimeException("pre-drain WAL failure"); };
            int stPre = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, sPre,
                List.of(in0), List.of(cat0), List.of(out0), List.of(water0), List.of(), List.of(), List.of(fe0), false
            );
            check(stPre == SpaceMultiblockEngine.STATUS_LOCK_BROKEN && fe0.totalDrained == 0L,
                "R3 P1-3a: Pre-drain PendingFeTick WAL failure aborts BEFORE drainEnergySafe (0 FE drained)");

            // Subcase 9c-ii: PendingFeTick WAL lands, 192k drained, all post-drain writes fail, chunk flush FAILS ->
            // (1) failed entry NOT dropped from memory, AND (2) hard reload from old NBT STILL locks with 0 extra FE!
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore sHard = new MemStore("minecraft:overworld");
            ItemStackHandler in1 = new ItemStackHandler(9);
            ItemStackHandler cat1 = new ItemStackHandler(1);
            ItemStackHandler out1 = new ItemStackHandler(9);
            in1.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat1.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid water1 = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe1 = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, sHard,
                List.of(in1), List.of(cat1), List.of(out1), List.of(water1), List.of(), List.of(), List.of(fe1), false
            );
            AtomicInteger wPost = new AtomicInteger(0);
            sHard.onBeforeWrite = () -> {
                if (wPost.incrementAndGet() >= 2) throw new RuntimeException("post-drain total storage outage");
            };
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, sHard,
                List.of(in1), List.of(cat1), List.of(out1), List.of(water1), List.of(), List.of(), List.of(fe1), false
            );
            // Chunk unload flush attempted WHILE outage is still active -> returns 0, MUST retain runtime lock!
            int flushedFailed = SpaceMultiblockEngine.flushPendingFaultsForChunk(
                "minecraft:overworld", new net.minecraft.world.level.ChunkPos(pos)
            );
            check(flushedFailed == 0 && SpaceMultiblockEngine.isRuntimeLocked("minecraft:overworld", pos)
                && sHard.tag.contains(SpaceMultiblockEngine.NBT_PENDING_FE_TICK),
                "R3 P1-3b: Failed chunk flush keeps runtime lock intact AND PendingFeTick WAL sits durably on disk");

            // Simulate HARD RESTART: wipe ALL in-memory caches/locks and rebuild brand-new Store from old NBT!
            CompoundTag diskSnapshot = sHard.tag.copy();
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore reloadedStore = new MemStore("minecraft:overworld");
            reloadedStore.tag = diskSnapshot;
            int stReloaded = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 2, reloadedStore,
                List.of(in1), List.of(cat1), List.of(out1), List.of(water1), List.of(), List.of(), List.of(fe1), false
            );
            check(stReloaded == SpaceMultiblockEngine.STATUS_LOCK_BROKEN
                && SpaceMultiblockEngine.isLockBroken(reloadedStore.tag)
                && reloadedStore.tag.getLong(SpaceMultiblockEngine.NBT_UNVERIFIED_ENERGY) == 192_000L
                && fe1.totalDrained == 192_000L,
                "R3 P1-3c: Hard reload from old NBT detects PendingFeTick WAL, locks fail-closed with 192k audit & 0 extra drain (NEVER 46,272,000)");
        }

        // 9d (P2): Stale mb.getParts() lag simulation — BE swapped at same BlockPos while stale part & old handler remain in list!
        // -> IMachine.ofMachine(liveBe) != oldPart MUST fail ownership check, pause safely, NEVER reuse old handler, and cache hit builds 0 wrappers!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            SpaceMultiblockEngine.MachineKey mk = new SpaceMultiblockEngine.MachineKey("minecraft:overworld", pos);
            Object ctrl = new Object();
            Object ctrlBe = new Object();
            Object stalePart = new Object();
            Object[] liveBeRef = new Object[]{ new Object() };
            Object[] liveMachineAtBeRef = new Object[]{ stalePart };
            ItemStackHandler oldHandler = new ItemStackHandler(9);
            AtomicInteger capBuilds = new AtomicInteger(0);

            SpaceMultiblockEngine.MultiblockPartSource src = new SpaceMultiblockEngine.MultiblockPartSource() {
                @Override public Object controllerIdentity() { return ctrl; }
                @Override public boolean isFormed() { return true; }
                @Override public boolean isControllerValid() { return true; }
                @Override public boolean isControllerChunkLoaded() { return true; }
                @Override public Object liveControllerBlockEntity() { return ctrlBe; }
                @Override public Object liveControllerMachine() { return ctrl; }
                @Override public void appendControllerPorts(List<net.neoforged.neoforge.items.IItemHandler> c, List<SpaceMultiblockEngine.EnergyPort> e) {}
                @Override public List<SpaceMultiblockEngine.PartIdentitySnapshot> inspectPartIdentities() {
                    return List.of(new SpaceMultiblockEngine.PartIdentitySnapshot(
                        stalePart, pos.north(), true, true, true, liveBeRef[0], false, liveMachineAtBeRef[0]
                    ));
                }
                @Override public SpaceMultiblockEngine.PartCapabilityBundle buildPartCapabilities(SpaceMultiblockEngine.PartIdentitySnapshot id) {
                    capBuilds.incrementAndGet();
                    return new SpaceMultiblockEngine.PartCapabilityBundle(oldHandler, null, null, null, null, null);
                }
            };

            SpaceMultiblockEngine.CollectedParts hit1 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            SpaceMultiblockEngine.CollectedParts hit2 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            SpaceMultiblockEngine.CollectedParts hit3 = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(hit1 == hit2 && hit2 == hit3 && hit1.allPartsValid() && capBuilds.get() == 1,
                "R3 P2a: 3 consecutive cache hits build capability wrappers ONLY ONCE (lightweight identity check)");

            // Swap BE at same pos (new BE hosts a DIFFERENT machine), while stale mb.getParts() still holds stalePart & oldHandler!
            liveBeRef[0] = new Object();
            liveMachineAtBeRef[0] = new Object(); // != stalePart!
            SpaceMultiblockEngine.CollectedParts staleRes = SpaceMultiblockEngine.getOrCollectParts(mk, src);
            check(!staleRes.allPartsValid() && staleRes.itemInputs().isEmpty()
                && SpaceMultiblockEngine.getPartCacheSize() == 0 && capBuilds.get() == 1,
                "R3 P2b: BE swap with stale part list fails IMachine ownership check -> allPartsValid=false, old handler NEVER reused, cache evicted");
        }
    }

    private static void testSuite10_AuditRound4Final(HolderLookup.Provider reg, BlockPos pos) {
        // 10a (P1-1a): Normal running T1 with 1 escrowed book; on non-cancelable removal, dying BE rejects NBT clear!
        // -> settleNonCancelableRemoval hands off exact 1 book ONCE via SETTLED_REMOVAL_KEYS; repeat calls on stale store return 0!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r4_10a/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore("minecraft:overworld");
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            int stStart = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
            check(stStart == SpaceMultiblockEngine.STATUS_RUNNING && store.tag.contains(SpaceMultiblockEngine.NBT_INSTANCE_ID),
                "R4 10a: Normal T1 start persists CmnhSpaceInstanceId");

            // Dying BE rejects setCustomData during non-cancelable onMachineRemoved!
            store.onBeforeWrite = () -> { throw new RuntimeException("simulated dying BE write failure on removal"); };
            SpaceMultiblockEngine.RemovalDrops handoff1 = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, store, "minecraft:overworld", pos
            );
            int books1 = 0;
            for (ItemStack d : handoff1.verifiedDrops()) if (d.is(Items.BOOK)) books1 += d.getCount();
            check(!handoff1.settlementFailed() && books1 == 1,
                "R4 10a: settleNonCancelableRemoval hands off exact 1 escrowed keep book when dying BE rejects NBT clear");

            // Calling settleNonCancelableRemoval or settleRemoval again on stale store MUST return 0 drops (NEVER double-drop)!
            store.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops handoff2 = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, store, "minecraft:overworld", pos
            );
            SpaceMultiblockEngine.RemovalDrops handoff3 = SpaceMultiblockEngine.settleRemoval(
                reg, store, "minecraft:overworld", pos
            );
            check(handoff2.verifiedDrops().isEmpty() && handoff3.verifiedDrops().isEmpty(),
                "R4 10a: Repeat removal settlement on stale store returns 0 drops (strict single-shot dedup)");
        }

        // 10b (P1-1b): Instance ownership isolation —
        // (i) After 9b write-deny + hatch reject + failed settleRemoval on old T1, placing a BRAND-NEW blank D1 at same (dim, pos)
        //     NEVER gets locked to STATUS_LOCK_BROKEN (6), NEVER inherits old 8 planks / 1 book / 500mB water, and removing D1 drops 0 old items!
        // (ii) After 9c energy outage on old T1, placing a BRAND-NEW blank Store at same (dim, pos) NEVER inherits old CmnhSpaceJob!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r4_10b/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r4_10b/d1", SpaceMultiblockEngine.ID_RELIC_APPRAISAL.toString(), null,
                List.of("minecraft:experience_bottle|2", "minecraft:amethyst_shard|1", "minecraft:paper|4"),
                List.of(), List.of(), 0, 0, List.of("minecraft:quartz|1"),
                16384L, 160, true, null, 160
            );
            MemStore oldT1 = new MemStore("minecraft:overworld");
            AtomicInteger wT1 = new AtomicInteger(0);
            oldT1.onBeforeWrite = () -> { if (wT1.incrementAndGet() >= 2) throw new RuntimeException("old T1 persistent write-deny"); };
            ItemStackHandler rejIn = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler rejCat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            rejIn.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            rejCat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid rejWater = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) { return 0; }
            };
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, oldT1,
                List.of(rejIn), List.of(rejCat), List.of(out), List.of(rejWater), List.of(), List.of(), List.of(fe), false
            );
            SpaceMultiblockEngine.RemovalDrops oldFail = SpaceMultiblockEngine.settleRemoval(reg, oldT1, "minecraft:overworld", pos);
            check(oldFail.settlementFailed() && SpaceMultiblockEngine.isRuntimeLocked(oldT1, "minecraft:overworld", pos),
                "R4 10b-i: Old T1 failed settleRemoval keeps oldT1 instance-locked");

            // Now place a brand-new blank D1 at the EXACT SAME (overworld, pos)!
            MemStore newD1 = new MemStore("minecraft:overworld");
            ItemStackHandler d1In = new ItemStackHandler(9);
            ItemStackHandler d1Out = new ItemStackHandler(9);
            int stD1 = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld", 1, newD1,
                List.of(d1In), List.of(), List.of(d1Out), List.of(), List.of(), List.of(), List.of(fe), false
            );
            check(stD1 == SpaceMultiblockEngine.STATUS_IDLE
                && !SpaceMultiblockEngine.isRuntimeLocked(newD1, "minecraft:overworld", pos)
                && !SpaceMultiblockEngine.shouldBlockCancelableBreak(reg, newD1, "minecraft:overworld", pos)
                && newD1.tag.isEmpty(),
                "R4 10b-i: Brand-new blank D1 at same BlockPos stays clean IDLE (NEVER locked=6, NEVER inherits old T1 items/water)");
            SpaceMultiblockEngine.RemovalDrops d1Drops = SpaceMultiblockEngine.settleRemoval(reg, newD1, "minecraft:overworld", pos);
            check(d1Drops.verifiedDrops().isEmpty() && d1Drops.unreturnedFluids().isEmpty(),
                "R4 10b-i: Removing new D1 drops ZERO old T1 items or water");

            // Subcase 10b-ii: After 9c energy outage on old T1, brand-new blank Store NEVER inherits old T1 CmnhSpaceJob!
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore oldT1Fe = new MemStore("minecraft:overworld");
            ItemStackHandler inFe = new ItemStackHandler(9);
            ItemStackHandler catFe = new ItemStackHandler(1);
            inFe.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catFe.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid wFe = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, oldT1Fe,
                List.of(inFe), List.of(catFe), List.of(out), List.of(wFe), List.of(), List.of(), List.of(fe), false
            );
            AtomicInteger wPost = new AtomicInteger(0);
            oldT1Fe.onBeforeWrite = () -> { if (wPost.incrementAndGet() >= 2) throw new RuntimeException("fe outage"); };
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, oldT1Fe,
                List.of(inFe), List.of(catFe), List.of(out), List.of(wFe), List.of(), List.of(), List.of(fe), false
            );
            MemStore freshStore = new MemStore("minecraft:overworld");
            int stFresh = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_RELIC_APPRAISAL, pos, "minecraft:overworld", 2, freshStore,
                List.of(d1In), List.of(), List.of(d1Out), List.of(), List.of(), List.of(), List.of(fe), false
            );
            check(stFresh == SpaceMultiblockEngine.STATUS_IDLE
                && !freshStore.tag.contains(SpaceMultiblockEngine.NBT_JOB)
                && freshStore.tag.isEmpty(),
                "R4 10b-ii: Brand-new blank Store after 9c FE outage NEVER inherits old T1 CmnhSpaceJob");
        }

        // 10c (P1-2): Cross-process restart of 9b (flush=0, copy NBT, clearRuntimeDiagnostics, rebuild Store) ->
        // shouldBlockCancelableBreak STAYS true, verifiedDrops=[], AND full component audit receipts preserve 8 planks + 1 book + 500mB water!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r4_10c/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore("minecraft:overworld");
            AtomicInteger wCnt = new AtomicInteger(0);
            store.onBeforeWrite = () -> { if (wCnt.incrementAndGet() >= 2) throw new RuntimeException("post-staging outage"); };
            ItemStackHandler rejIn = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler rejCat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            ItemStack namedPlanks = new ItemStack(Items.OAK_PLANKS, 8);
            namedPlanks.set(DataComponents.CUSTOM_NAME, Component.literal("StagedAlloy#99"));
            ItemStack namedBook = new ItemStack(Items.BOOK, 1);
            namedBook.set(DataComponents.CUSTOM_NAME, Component.literal("StagedBlueprint#99"));
            rejIn.setStackInSlot(0, namedPlanks);
            rejCat.setStackInSlot(0, namedBook);
            MemFluid rejWater = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) { return 0; }
            };
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(rejIn), List.of(rejCat), List.of(out), List.of(rejWater), List.of(), List.of(), List.of(fe), false
            );
            int flushed = SpaceMultiblockEngine.flushPendingFaultsForChunk(
                "minecraft:overworld", new net.minecraft.world.level.ChunkPos(pos)
            );
            check(flushed == 0, "R4 10c: Flush returns 0 during ongoing outage");

            // Simulate full cross-process restart!
            CompoundTag persistedDisk = store.tag.copy();
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore restarted = new MemStore("minecraft:overworld");
            restarted.tag = persistedDisk;

            check(SpaceMultiblockEngine.shouldBlockCancelableBreak(reg, restarted, "minecraft:overworld", pos),
                "R4 10c: shouldBlockCancelableBreak STAYS true after cross-process restart with unresolved CmnhSpaceStaging");

            SpaceMultiblockEngine.RemovalDrops auditDrops = SpaceMultiblockEngine.settleRemoval(
                reg, restarted, "minecraft:overworld", pos
            );
            int audPlanks = 0, audBooks = 0, audWaterMb = 0;
            boolean plankCompOk = false, bookCompOk = false;
            for (ItemStack st : auditDrops.unverifiedAuditItems()) {
                if (st.is(Items.OAK_PLANKS)) {
                    audPlanks += st.getCount();
                    Component nm = st.get(DataComponents.CUSTOM_NAME);
                    if (nm != null && nm.getString().equals("StagedAlloy#99")) plankCompOk = true;
                }
                if (st.is(Items.BOOK)) {
                    audBooks += st.getCount();
                    Component nm = st.get(DataComponents.CUSTOM_NAME);
                    if (nm != null && nm.getString().equals("StagedBlueprint#99")) bookCompOk = true;
                }
            }
            for (FluidStack fs : auditDrops.unverifiedAuditFluids()) audWaterMb += fs.getAmount();
            check(!auditDrops.settlementFailed() && auditDrops.verifiedDrops().isEmpty()
                && audPlanks == 8 && plankCompOk && audBooks == 1 && bookCompOk && audWaterMb == 500
                && auditDrops.skippedUnverifiedCount() >= 2,
                "R4 10c: Hard-restart staging removal keeps verifiedDrops=[] AND preserves full 8+1 component items + 500mB water in audit receipts");
        }

        // 10d (P2): Active D2 where non-energy input hatch becomes invalid while energy hatch stays full ->
        // computeStatus MUST pause (NOT STATUS_RUNNING, fePerTick=0L, progress preserved); recovers to STATUS_RUNNING once input hatch returns!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r4_10d/d2", SpaceMultiblockEngine.ID_MAGNETIC_WORKS.toString(), null,
                List.of("minecraft:redstone|4"), List.of("minecraft:comparator|1"),
                List.of("minecraft:water|250"), 0, 0, List.of("minecraft:comparator|10"),
                512_000L, 320, false, null, 320
            );
            SpaceMultiblockEngine.MachineKey mk = new SpaceMultiblockEngine.MachineKey("minecraft:overworld", pos);
            MemStore store = new MemStore("minecraft:overworld");
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.REDSTONE, 4));
            cat.setStackInSlot(0, new ItemStack(Items.COMPARATOR, 1));
            MemFluid oil = new MemFluid(new FluidStack(Fluids.WATER, 250), 4_000);
            MemEnergy fe = new MemEnergy(200_000_000L, 200_000_000L, 1_048_576L);

            // Run 11 ticks (1 start + 10 work ticks -> progressTicks=10)
            runTicks(reg, SpaceMultiblockEngine.ID_MAGNETIC_WORKS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(oil), List.of(), List.of(fe), 11);

            // Simulate non-energy input hatch invalid while energy hatch is still full & healthy!
            SpaceMultiblockEngine.CollectedParts degradedParts = new SpaceMultiblockEngine.CollectedParts(
                new Object(), new Object(), List.of(), List.of(), false,
                List.of(), List.of(cat), List.of(out), List.of(oil), List.of(), List.of(), List.of(fe)
            );
            SpaceMultiblockEngine.SpaceMachineStatus pausedSt = SpaceMultiblockEngine.computeStatus(
                reg, mk, null, store, degradedParts
            );
            check(pausedSt.formed()
                && pausedSt.statusCode() != SpaceMultiblockEngine.STATUS_RUNNING
                && pausedSt.fePerTick() == 0L
                && pausedSt.progressTicks() == 10 && pausedSt.durationTicks() == 320
                && pausedSt.activeRecipeId().equals("test:r4_10d/d2"),
                "R4 10d: Invalid non-energy hatch pauses computeStatus (NOT RUNNING, fePerTick=0, progress 10/320 preserved)");

            // Restore healthy parts -> computeStatus immediately reports STATUS_RUNNING with 512,000 FE/t and finishes cleanly!
            SpaceMultiblockEngine.CollectedParts healthyParts = new SpaceMultiblockEngine.CollectedParts(
                new Object(), new Object(), List.of(), List.of(), true,
                List.of(in), List.of(cat), List.of(out), List.of(oil), List.of(), List.of(), List.of(fe)
            );
            SpaceMultiblockEngine.SpaceMachineStatus resumedSt = SpaceMultiblockEngine.computeStatus(
                reg, mk, null, store, healthyParts
            );
            check(resumedSt.statusCode() == SpaceMultiblockEngine.STATUS_RUNNING
                && resumedSt.fePerTick() == 512_000L && resumedSt.progressTicks() == 10,
                "R4 10d: Restoring valid parts resumes STATUS_RUNNING with 512,000 FE/t");

            runTicks(reg, SpaceMultiblockEngine.ID_MAGNETIC_WORKS, pos, "minecraft:overworld",
                store, in, cat, out, List.of(oil), List.of(), List.of(fe), 315);
            check(countItem(out, Items.COMPARATOR) == 10 && countItem(cat, Items.COMPARATOR) == 1
                && fe.totalDrained == 163_840_000L,
                "R4 10d: Resumed D2 completes exact 10 comparators + 1 keep + 163,840,000 FE");
        }
    }

    private static void testSuite11_AuditRound5Final(HolderLookup.Provider reg, BlockPos pos) {
        // 11a (P1-1a): Transient single getCustomData() throw on settleNonCancelableRemoval auto-recovers 1 book immediately;
        // persistent read outage queues into PENDING_FAILED_REMOVALS without blind drop, and retryPendingFailedRemovals()
        // recovers exact 1 book once readable, with repeat call returning 0!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r5_11a/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            // Subcase A: single transient getCustomData() failure on removal -> immediate retry recovers 1 book!
            AtomicBoolean readThrowOnce = new AtomicBoolean(false);
            MemStore transientStore = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (readThrowOnce.compareAndSet(true, false)) {
                        throw new RuntimeException("simulated transient single getCustomData failure");
                    }
                    return super.getCustomData();
                }
            };
            ItemStackHandler inA = new ItemStackHandler(9);
            ItemStackHandler catA = new ItemStackHandler(1);
            ItemStackHandler outA = new ItemStackHandler(9);
            inA.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catA.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid wA = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, transientStore,
                List.of(inA), List.of(catA), List.of(outA), List.of(wA), List.of(), List.of(), List.of(fe), false
            );
            readThrowOnce.set(true);
            SpaceMultiblockEngine.RemovalDrops dTrans = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, transientStore, "minecraft:overworld", pos
            );
            int booksTrans = 0;
            for (ItemStack st : dTrans.verifiedDrops()) if (st.is(Items.BOOK)) booksTrans += st.getCount();
            check(!dTrans.settlementFailed() && booksTrans == 1 && SpaceMultiblockEngine.getPendingFailedRemovalCount() == 0,
                "R5 11a-i: Single transient getCustomData() throw auto-retries and immediately recovers exact 1 book");

            // Subcase B: persistent read failure -> queued in PENDING_FAILED_REMOVALS + stub in SpaceRemovalReceiptData (0 blind drop);
            // once readable, retryPendingFailedRemovals() recovers exact 1 book, and repeat call returns empty!
            AtomicBoolean blockReads = new AtomicBoolean(false);
            MemStore persistFailStore = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (blockReads.get()) throw new RuntimeException("simulated persistent read outage");
                    return super.getCustomData();
                }
            };
            ItemStackHandler inB = new ItemStackHandler(9);
            ItemStackHandler catB = new ItemStackHandler(1);
            inB.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catB.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid wB = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 1, persistFailStore,
                List.of(inB), List.of(catB), List.of(outA), List.of(wB), List.of(), List.of(), List.of(fe), false
            );
            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            blockReads.set(true);
            SpaceMultiblockEngine.RemovalDrops dQueued = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts, persistFailStore, "minecraft:overworld", pos
            );
            check(dQueued.settlementFailed() && dQueued.verifiedDrops().isEmpty()
                && SpaceMultiblockEngine.getPendingFailedRemovalCount() == 1
                && receipts.getPendingFailedStubs().size() == 1,
                "R5 11a-ii: Persistent getCustomData() failure queues deferred retry + persists stub without blind drop");

            // Recover reads -> retryPendingFailedRemovals() delivers exact 1 book and clears stub!
            blockReads.set(false);
            List<SpaceMultiblockEngine.RemovalDrops> retried = SpaceMultiblockEngine.retryPendingFailedRemovals();
            int retriedBooks = 0;
            for (SpaceMultiblockEngine.RemovalDrops rd : retried) {
                for (ItemStack st : rd.verifiedDrops()) if (st.is(Items.BOOK)) retriedBooks += st.getCount();
            }
            SpaceMultiblockEngine.RemovalDrops repeatCall = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts, persistFailStore, "minecraft:overworld", pos
            );
            check(retried.size() == 1 && retriedBooks == 1
                && SpaceMultiblockEngine.getPendingFailedRemovalCount() == 0
                && receipts.getPendingFailedStubs().isEmpty()
                && repeatCall.verifiedDrops().isEmpty(),
                "R5 11a-ii: retryPendingFailedRemovals() delivers exact 1 book, clears stub, and repeat call drops 0");
        }

        // 11b (P1-1b): Legacy 0.15.3 pure-refund NBT (NO instanceId, NO batchId, only PendingInputRefundItems=[book] + LockBroken=true):
        // 1st non-cancelable removal throws before NBT clear, 2nd call after recovery on SAME old store -> exact 1 book total (NEVER 2)!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore legacyStore = new MemStore("minecraft:overworld");
            net.minecraft.nbt.ListTag rList = new net.minecraft.nbt.ListTag();
            rList.add(SpaceMultiblockEngine.encodeRefundItem(
                reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))
            ));
            legacyStore.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, rList);
            legacyStore.tag.putBoolean(SpaceMultiblockEngine.NBT_LOCK_BROKEN, true);

            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            legacyStore.onBeforeWrite = () -> { throw new RuntimeException("legacy store NBT clear failed"); };
            SpaceMultiblockEngine.RemovalDrops first = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts, legacyStore, "minecraft:overworld", pos
            );
            int b1 = 0;
            for (ItemStack st : first.verifiedDrops()) if (st.is(Items.BOOK)) b1 += st.getCount();

            legacyStore.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops second = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts, legacyStore, "minecraft:overworld", pos
            );
            int b2 = 0;
            for (ItemStack st : second.verifiedDrops()) if (st.is(Items.BOOK)) b2 += st.getCount();
            check(!first.settlementFailed() && b1 == 1 && b2 == 0 && (b1 + b2) == 1,
                "R5 11b: Legacy 0.15.3 pure-refund NBT (no instanceId/batchId) uses identical stable dedup key -> exact 1 book (NEVER 2)");
        }

        // 11c (P1-2): 10c named StagedAlloy#99 (8 planks), StagedBlueprint#99 (1 book), 500mB water after restart ->
        // settleNonCancelableRemoval persists RemovalAuditRecord into SpaceRemovalReceiptData -> save() -> load()
        // round-trip recovers ALL items WITH FULL DataComponents & 500mB water by settlementKey, while verifiedDrops=[]!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r5_11c/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore("minecraft:overworld");
            AtomicInteger wCnt = new AtomicInteger(0);
            store.onBeforeWrite = () -> { if (wCnt.incrementAndGet() >= 2) throw new RuntimeException("post-staging outage"); };
            ItemStackHandler rejIn = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler rejCat = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            };
            ItemStackHandler out = new ItemStackHandler(9);
            ItemStack namedPlanks = new ItemStack(Items.OAK_PLANKS, 8);
            namedPlanks.set(DataComponents.CUSTOM_NAME, Component.literal("StagedAlloy#99"));
            ItemStack namedBook = new ItemStack(Items.BOOK, 1);
            namedBook.set(DataComponents.CUSTOM_NAME, Component.literal("StagedBlueprint#99"));
            rejIn.setStackInSlot(0, namedPlanks);
            rejCat.setStackInSlot(0, namedBook);
            MemFluid rejWater = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000) {
                @Override public int fill(FluidStack r, IFluidHandler.FluidAction a) { return 0; }
            };
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(rejIn), List.of(rejCat), List.of(out), List.of(rejWater), List.of(), List.of(), List.of(fe), false
            );

            // Simulate hard restart, then run production settleNonCancelableRemoval into SpaceRemovalReceiptData
            CompoundTag diskNbt = store.tag.copy();
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            MemStore restarted = new MemStore("minecraft:overworld");
            restarted.tag = diskNbt;
            SpaceMultiblockEngine.SpaceRemovalReceiptData liveReceipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            SpaceMultiblockEngine.RemovalDrops drops = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, liveReceipts, restarted, "minecraft:overworld", pos
            );
            String key = drops.settlementKey();
            check(drops.verifiedDrops().isEmpty() && key != null && !key.isEmpty(),
                "R5 11c: Non-cancelable removal of unresolved staging keeps verifiedDrops=[] and produces stable settlementKey");

            // Full SavedData save() -> load() NBT round-trip!
            CompoundTag savedReceiptNbt = liveReceipts.save(new CompoundTag(), reg);
            SpaceMultiblockEngine.SpaceRemovalReceiptData reloadedReceipts =
                SpaceMultiblockEngine.SpaceRemovalReceiptData.load(savedReceiptNbt, reg);
            SpaceMultiblockEngine.RemovalAuditRecord rec = reloadedReceipts.getAuditRecord(key);
            int recPlanks = 0, recBooks = 0, recWater = 0;
            boolean plankNameOk = false, bookNameOk = false;
            if (rec != null) {
                for (ItemStack st : rec.unverifiedAuditItems()) {
                    if (st.is(Items.OAK_PLANKS)) {
                        recPlanks += st.getCount();
                        Component nm = st.get(DataComponents.CUSTOM_NAME);
                        if (nm != null && nm.getString().equals("StagedAlloy#99")) plankNameOk = true;
                    }
                    if (st.is(Items.BOOK)) {
                        recBooks += st.getCount();
                        Component nm = st.get(DataComponents.CUSTOM_NAME);
                        if (nm != null && nm.getString().equals("StagedBlueprint#99")) bookNameOk = true;
                    }
                }
                for (FluidStack fs : rec.unverifiedAuditFluids()) recWater += fs.getAmount();
            }
            check(rec != null && reloadedReceipts.isSettled(key)
                && recPlanks == 8 && plankNameOk && recBooks == 1 && bookNameOk && recWater == 500
                && rec.skippedUnverifiedCount() >= 2,
                "R5 11c: SpaceRemovalReceiptData save()->load() preserves exact StagedAlloy#99 (8) + StagedBlueprint#99 (1) + 500mB water by settlementKey");
        }

        // 11d (P2-1): Fluid with custom DataComponent (CUSTOM_NAME=TankTrace#99) rejected BEFORE consuming ANY item or writing staging!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r5_11d/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore store = new MemStore("minecraft:overworld");
            ItemStackHandler in = new ItemStackHandler(9);
            ItemStackHandler cat = new ItemStackHandler(1);
            ItemStackHandler out = new ItemStackHandler(9);
            in.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            cat.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            FluidStack taggedWater = new FluidStack(Fluids.WATER, 500);
            taggedWater.set(DataComponents.CUSTOM_NAME, Component.literal("TankTrace#99"));
            MemFluid fluidPort = new MemFluid(taggedWater, 4_000);
            MemEnergy fe = new MemEnergy(100_000_000L, 100_000_000L, 262144L);

            int st = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, store,
                List.of(in), List.of(cat), List.of(out), List.of(fluidPort), List.of(), List.of(), List.of(fe), false
            );
            check(st == SpaceMultiblockEngine.STATUS_IDLE
                && countItem(in, Items.OAK_PLANKS) == 8 && countItem(cat, Items.BOOK) == 1
                && fluidPort.fluid.getAmount() == 500
                && store.tag.isEmpty() && store.dirtyCalls == 0,
                "R5 11d: Tagged fluid (CUSTOM_NAME=TankTrace#99) rejected cleanly at pre-check (0 items consumed, 0 fluid consumed, 0 staging writes)");
        }
    }

    private static SpaceMultiblockEngine.StateStore wrapProxyStore(MemStore delegate) {
        return new SpaceMultiblockEngine.StateStore() {
            @Override public CompoundTag getCustomData() { return delegate.getCustomData(); }
            @Override public void setCustomData(CompoundTag tag) { delegate.setCustomData(tag); }
            @Override public void markDirty() { delegate.markDirty(); }
            @Override public String dimensionId() { return delegate.dimensionId(); }
        };
    }

    private static void testSuite12_AuditRound6Final(HolderLookup.Provider reg, BlockPos pos) {
        // 12a + 12b + 12c (P1): Legacy 0.15.3 pure-refund NBT (NO instanceId, NO batchId) uses canonical payload SHA-256
        // dedup key -> 1 + 0 across fresh StateStore adapter proxies (12a), 1 + 0 across SpaceRemovalReceiptData save/load
        // reload + copied NBT + clearRuntimeDiagnostics + fresh proxy (12b), and NEVER swallows a brand-new 0.15.6 machine
        // placed at the exact same (overworld, pos) (12c)!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r6_12c/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );

            MemStore backing = new MemStore("minecraft:overworld");
            net.minecraft.nbt.ListTag rList = new net.minecraft.nbt.ListTag();
            rList.add(SpaceMultiblockEngine.encodeRefundItem(
                reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))
            ));
            backing.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, rList);
            backing.tag.putBoolean(SpaceMultiblockEngine.NBT_LOCK_BROKEN, true);

            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            backing.onBeforeWrite = () -> { throw new RuntimeException("legacy backing NBT clear refused"); };

            // 12a: Proxy #1 fails NBT clear -> single-shot handoff yields 1 book with canonical legacy SHA-256 key
            SpaceMultiblockEngine.StateStore proxy1 = wrapProxyStore(backing);
            SpaceMultiblockEngine.RemovalDrops first = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts, proxy1, "minecraft:overworld", pos
            );
            int b1 = 0;
            for (ItemStack st : first.verifiedDrops()) if (st.is(Items.BOOK)) b1 += st.getCount();
            String expectedPrefix = "legacy:minecraft:overworld@" + pos.asLong() + ":sha256:";
            String key1 = first.settlementKey();
            boolean validShaKey = key1 != null && key1.startsWith(expectedPrefix)
                && key1.length() == expectedPrefix.length() + 64;

            // Recover write, wrap SAME backing store in BRAND-NEW Proxy #2 -> must be 0 drops!
            backing.onBeforeWrite = null;
            SpaceMultiblockEngine.StateStore proxy2 = wrapProxyStore(backing);
            SpaceMultiblockEngine.RemovalDrops second = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receipts, proxy2, "minecraft:overworld", pos
            );
            int b2 = 0;
            for (ItemStack st : second.verifiedDrops()) if (st.is(Items.BOOK)) b2 += st.getCount();
            check(!first.settlementFailed() && validShaKey && b1 == 1 && b2 == 0 && (b1 + b2) == 1,
                "R6 12a: Legacy 0.15.3 NBT across brand-new StateStore proxy#1 -> proxy#2 uses canonical SHA-256 key -> exact 1+0 books");

            // 12b: Save -> load SpaceRemovalReceiptData + copy legacy NBT (reversed key insertion order!) + clearRuntimeDiagnostics + Proxy #3 -> STILL 0 drops!
            CompoundTag savedReceiptsTag = receipts.save(new CompoundTag(), reg);
            SpaceMultiblockEngine.SpaceRemovalReceiptData reloadedReceipts =
                SpaceMultiblockEngine.SpaceRemovalReceiptData.load(savedReceiptsTag, reg);
            MemStore copiedBacking = new MemStore("minecraft:overworld");
            // Insert keys in reverse order to also prove canonical key-order independence!
            copiedBacking.tag.putBoolean(SpaceMultiblockEngine.NBT_LOCK_BROKEN, true);
            copiedBacking.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, rList.copy());
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            SpaceMultiblockEngine.StateStore proxy3 = wrapProxyStore(copiedBacking);
            SpaceMultiblockEngine.RemovalDrops third = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, reloadedReceipts, proxy3, "minecraft:overworld", pos
            );
            int b3 = 0;
            for (ItemStack st : third.verifiedDrops()) if (st.is(Items.BOOK)) b3 += st.getCount();
            check(reloadedReceipts.isSettled(key1) && b3 == 0 && (b1 + b2 + b3) == 1,
                "R6 12b: After SavedData save->load + clearRuntimeDiagnostics + copied legacy NBT + brand-new proxy#3 -> exact 1+0+0 books");

            // 12c: Brand-new 0.15.6 machine placed at the EXACT SAME (overworld, pos) with the SAME reloadedReceipts -> NOT swallowed!
            MemStore freshNewMachine = new MemStore("minecraft:overworld");
            ItemStackHandler inC = new ItemStackHandler(9);
            ItemStackHandler catC = new ItemStackHandler(1);
            ItemStackHandler outC = new ItemStackHandler(9);
            inC.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catC.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid waterC = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy feC = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            int statusNew = SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, freshNewMachine,
                List.of(inC), List.of(catC), List.of(outC), List.of(waterC), List.of(), List.of(), List.of(feC), false
            );
            SpaceMultiblockEngine.RemovalDrops newMachineDrops = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, reloadedReceipts, freshNewMachine, "minecraft:overworld", pos
            );
            int newBooks = 0;
            for (ItemStack st : newMachineDrops.verifiedDrops()) if (st.is(Items.BOOK)) newBooks += st.getCount();
            check(statusNew == SpaceMultiblockEngine.STATUS_RUNNING
                && !newMachineDrops.settlementFailed()
                && newMachineDrops.settlementKey() != null
                && !newMachineDrops.settlementKey().equals(key1)
                && !newMachineDrops.settlementKey().startsWith("legacy:")
                && newBooks == 1,
                "R6 12c: Brand-new 0.15.6 machine at same (overworld, pos) runs cleanly & returns its own escrowed book (never swallowed by legacy key)");
        }

        // 12d (P2): PENDING_FAILED_REMOVALS per-server isolation + LevelEvent.Unload / ServerStoppingEvent eviction
        // keeps persisted stubs in SpaceRemovalReceiptData while freeing all in-memory references for the unloaded dim/stopped server!
        {
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r6_12d/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            final Object serverA = new Object();
            final Object serverB = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receiptsA = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receiptsB = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();

            AtomicBoolean blockAOverworld = new AtomicBoolean(true);
            AtomicBoolean blockANether = new AtomicBoolean(true);
            AtomicBoolean blockBOverworld = new AtomicBoolean(false);

            MemStore storeAOverworld = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (blockAOverworld.get()) throw new RuntimeException("serverA overworld read outage");
                    return super.getCustomData();
                }
            };
            MemStore storeANether = new MemStore("minecraft:the_nether") {
                @Override public CompoundTag getCustomData() {
                    if (blockANether.get()) throw new RuntimeException("serverA nether read outage");
                    return super.getCustomData();
                }
            };
            MemStore storeBOverworld = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (blockBOverworld.get()) throw new RuntimeException("serverB overworld read outage");
                    return super.getCustomData();
                }
            };
            // Start a valid batch on serverB so it holds 1 real escrowed book once recovered
            ItemStackHandler inB = new ItemStackHandler(9);
            ItemStackHandler catB = new ItemStackHandler(1);
            ItemStackHandler outB = new ItemStackHandler(9);
            inB.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catB.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid waterB = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy feB = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, storeBOverworld,
                List.of(inB), List.of(catB), List.of(outB), List.of(waterB), List.of(), List.of(), List.of(feB), false
            );
            blockBOverworld.set(true);

            // Enqueue all 3 persistent read failures under their respective server scopes
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receiptsA, serverA, storeAOverworld, "minecraft:overworld", pos);
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receiptsA, serverA, storeANether, "minecraft:the_nether", pos);
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receiptsB, serverB, storeBOverworld, "minecraft:overworld", pos);
            check(SpaceMultiblockEngine.getPendingFailedRemovalCount() == 3
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverA) == 2
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverB) == 1
                && receiptsA.getPendingFailedStubs().size() == 2
                && receiptsB.getPendingFailedStubs().size() == 1,
                "R6 12d-i: Server-scoped pending failed removals queued with persisted stubs (A=2, B=1)");

            // Recover serverB reads, then tick/retry ONLY serverA -> serverB MUST NOT be touched!
            blockBOverworld.set(false);
            List<SpaceMultiblockEngine.RemovalDrops> retriedA = SpaceMultiblockEngine.retryPendingFailedRemovalsForScope(serverA);
            check(retriedA.isEmpty()
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverB) == 1
                && receiptsB.getPendingFailedStubs().size() == 1,
                "R6 12d-ii: Retrying serverA NEVER touches serverB pending removals (strict server isolation)");

            // Unload overworld on serverA -> evicts overworld entry from memory while KEEPING persisted stub in receiptsA!
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForDimension(serverA, "minecraft:overworld");
            check(SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverA) == 1
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverB) == 1
                && receiptsA.getPendingFailedStubs().size() == 2,
                "R6 12d-iii: Dimension unload evicts in-memory entry for (serverA, overworld) while preserving SavedData stub & serverB");

            // Stop serverA -> evicts remaining serverA entries from memory while KEEPING both persisted stubs in receiptsA!
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForServer(serverA);
            check(SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverA) == 0
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(serverB) == 1
                && receiptsA.getPendingFailedStubs().size() == 2,
                "R6 12d-iv: Server stop evicts all serverA strong refs from memory while preserving SavedData stubs & leaving serverB intact");

            // Now retry serverB -> delivers exact 1 book, clears serverB stub, total pending drops to 0!
            List<SpaceMultiblockEngine.RemovalDrops> retriedB = SpaceMultiblockEngine.retryPendingFailedRemovalsForScope(serverB);
            int booksB = 0;
            for (SpaceMultiblockEngine.RemovalDrops rd : retriedB) {
                for (ItemStack st : rd.verifiedDrops()) if (st.is(Items.BOOK)) booksB += st.getCount();
            }
            check(retriedB.size() == 1 && booksB == 1
                && SpaceMultiblockEngine.getPendingFailedRemovalCount() == 0
                && receiptsB.getPendingFailedStubs().isEmpty(),
                "R6 12d-v: Retrying serverB cleanly settles exact 1 book and empties queue & serverB stub");
        }
    }

    private static void testSuite13_AuditRound7Final(HolderLookup.Provider reg, BlockPos pos) {
        // 13a + 13b (P1-1): Save-bound receipt isolation — independent saves A & B (both legacy NBT AND identical
        // instanceId save copy) NEVER cross-contaminate each other (A=1, B=1), while same-save repeat & save->load
        // reload remain strictly 1+0!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            final Object scopeA = new Object();
            final Object scopeB = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receiptsA = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receiptsB = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();

            // Subcase 1: identical legacy 0.15.3 pure-refund NBT (1 book) in two independent saves A & B
            net.minecraft.nbt.ListTag legacyBookList = new net.minecraft.nbt.ListTag();
            legacyBookList.add(SpaceMultiblockEngine.encodeRefundItem(
                reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))
            ));
            MemStore legacyA = new MemStore("minecraft:overworld");
            legacyA.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, legacyBookList.copy());
            legacyA.tag.putBoolean(SpaceMultiblockEngine.NBT_LOCK_BROKEN, true);
            CompoundTag legacySnapshotA = legacyA.tag.copy();

            MemStore legacyB = new MemStore("minecraft:overworld");
            legacyB.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, legacyBookList.copy());
            legacyB.tag.putBoolean(SpaceMultiblockEngine.NBT_LOCK_BROKEN, true);

            SpaceMultiblockEngine.RemovalDrops dropsLegA = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receiptsA, scopeA, legacyA, "minecraft:overworld", pos
            );
            // Stop / unload save A
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForDimension(scopeA, "minecraft:overworld");
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForServer(scopeA);

            // Now settle independent save B with its own fresh receiptsB
            SpaceMultiblockEngine.RemovalDrops dropsLegB = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receiptsB, scopeB, legacyB, "minecraft:overworld", pos
            );
            int legA = 0, legB = 0;
            for (ItemStack st : dropsLegA.verifiedDrops()) if (st.is(Items.BOOK)) legA += st.getCount();
            for (ItemStack st : dropsLegB.verifiedDrops()) if (st.is(Items.BOOK)) legB += st.getCount();
            check(legA == 1 && legB == 1
                && dropsLegB.settlementKey() != null
                && receiptsA.isSettled(dropsLegA.settlementKey())
                && receiptsB.isSettled(dropsLegB.settlementKey()),
                "R7 13a-i: Independent saves A & B with identical legacy NBT at same pos yield 1+1 (zero cross-save key leak)");

            // Subcase 2: identical CmnhSpaceInstanceId + BatchId (copied world save A & B)
            SpaceMultiblockEngine.clearAllRecipes();
            SpaceMultiblockEngine.registerFactoryRecipe(
                "test:r7_13a/t1", SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS.toString(), null,
                List.of("#c:ingots/steel|8"), List.of("minecraft:book|1"),
                List.of("minecraft:water|500"), 0, 0, List.of("minecraft:iron_block|8"),
                192000L, 240, false, null, 240
            );
            MemStore proto = new MemStore("minecraft:overworld");
            ItemStackHandler inP = new ItemStackHandler(9);
            ItemStackHandler catP = new ItemStackHandler(1);
            ItemStackHandler outP = new ItemStackHandler(9);
            inP.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 8));
            catP.setStackInSlot(0, new ItemStack(Items.BOOK, 1));
            MemFluid wP = new MemFluid(new FluidStack(Fluids.WATER, 500), 4_000);
            MemEnergy feP = new MemEnergy(100_000_000L, 100_000_000L, 262144L);
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_HEAVY_OIL_PRESS, pos, "minecraft:overworld", 0, proto,
                List.of(inP), List.of(catP), List.of(outP), List.of(wP), List.of(), List.of(), List.of(feP), false
            );
            CompoundTag copiedWorldNbt = proto.tag.copy();
            MemStore copyA = new MemStore("minecraft:overworld");
            copyA.tag = copiedWorldNbt.copy();
            MemStore copyB = new MemStore("minecraft:overworld");
            copyB.tag = copiedWorldNbt.copy();

            SpaceMultiblockEngine.SpaceRemovalReceiptData copyReceiptsA = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            SpaceMultiblockEngine.SpaceRemovalReceiptData copyReceiptsB = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            SpaceMultiblockEngine.RemovalDrops dCopyA = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, copyReceiptsA, scopeA, copyA, "minecraft:overworld", pos
            );
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForServer(scopeA);
            SpaceMultiblockEngine.RemovalDrops dCopyB = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, copyReceiptsB, scopeB, copyB, "minecraft:overworld", pos
            );
            int cA = 0, cB = 0;
            for (ItemStack st : dCopyA.verifiedDrops()) if (st.is(Items.BOOK)) cA += st.getCount();
            for (ItemStack st : dCopyB.verifiedDrops()) if (st.is(Items.BOOK)) cB += st.getCount();
            check(cA == 1 && cB == 1
                && dCopyB.settlementKey() != null
                && copyReceiptsB.isSettled(dCopyB.settlementKey()),
                "R7 13a-ii: Independent save copies with identical instanceId+batchId yield 1+1 and populate receiptsB");

            // 13b: Repeat call on save A with SAME receiptsA AND after receiptsA save->load reload -> strictly 1+0+0!
            MemStore repeatLegacyA1 = new MemStore("minecraft:overworld");
            repeatLegacyA1.tag = legacySnapshotA.copy();
            SpaceMultiblockEngine.RemovalDrops rep1 = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receiptsA, scopeA, repeatLegacyA1, "minecraft:overworld", pos
            );
            CompoundTag savedA = receiptsA.save(new CompoundTag(), reg);
            SpaceMultiblockEngine.SpaceRemovalReceiptData reloadedA = SpaceMultiblockEngine.SpaceRemovalReceiptData.load(savedA, reg);
            MemStore repeatLegacyA2 = new MemStore("minecraft:overworld");
            repeatLegacyA2.tag = legacySnapshotA.copy();
            SpaceMultiblockEngine.RemovalDrops rep2 = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, reloadedA, scopeA, repeatLegacyA2, "minecraft:overworld", pos
            );
            check(rep1.verifiedDrops().isEmpty() && rep2.verifiedDrops().isEmpty(),
                "R7 13b: Same-save repeat and save->load reloaded receiptsA remain strictly 1+0+0");
        }

        // 13c (P1-2a): Two DIFFERENT instances at the exact SAME (server, dim, pos) (1 book + 2 books) both suffer
        // persistent read failure -> both get distinct trackingIds & stubs, and upon recovery yield exact 3 books!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            final Object scope = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            AtomicBoolean block1 = new AtomicBoolean(true);
            AtomicBoolean block2 = new AtomicBoolean(true);

            MemStore inst1 = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (block1.get()) throw new RuntimeException("inst1 read outage");
                    return super.getCustomData();
                }
            };
            inst1.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r7-13c-inst-1");
            net.minecraft.nbt.ListTag r1 = new net.minecraft.nbt.ListTag();
            r1.add(SpaceMultiblockEngine.encodeRefundItem(reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))));
            inst1.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, r1);

            MemStore inst2 = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (block2.get()) throw new RuntimeException("inst2 read outage");
                    return super.getCustomData();
                }
            };
            inst2.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r7-13c-inst-2");
            net.minecraft.nbt.ListTag r2 = new net.minecraft.nbt.ListTag();
            r2.add(SpaceMultiblockEngine.encodeRefundItem(reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 2))));
            inst2.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, r2);

            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts, scope, inst1, "minecraft:overworld", pos);
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts, scope, inst2, "minecraft:overworld", pos);
            check(SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(scope) == 2
                && receipts.getPendingFailedStubs().size() == 2,
                "R7 13c-i: Two distinct instances at same (server, dim, pos) enqueue with distinct trackingIds & 2 stubs (zero overwrite)");

            block1.set(false);
            block2.set(false);
            List<SpaceMultiblockEngine.RemovalDrops> retried = SpaceMultiblockEngine.retryPendingFailedRemovalsForScope(scope);
            int totalBooks = 0;
            for (SpaceMultiblockEngine.RemovalDrops rd : retried) {
                for (ItemStack st : rd.verifiedDrops()) if (st.is(Items.BOOK)) totalBooks += st.getCount();
            }
            check(retried.size() == 2 && totalBooks == 3
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(scope) == 0
                && receipts.getPendingFailedStubs().isEmpty(),
                "R7 13c-ii: Recovering both same-pos instances settles exact 3 books (1+2) and clears both queue entries & stubs");
        }

        // 13d (P1-2b): SAME instance notified TWICE while unreadable -> distinct trackingIds, but on recovery
        // unified settlementKey deduplicates so total books == exact 1 (NEVER 2)!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            final Object scope = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            AtomicBoolean blockSame = new AtomicBoolean(true);
            MemStore sameInst = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (blockSame.get()) throw new RuntimeException("same instance read outage");
                    return super.getCustomData();
                }
            };
            sameInst.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r7-13d-same-inst");
            net.minecraft.nbt.ListTag rList = new net.minecraft.nbt.ListTag();
            rList.add(SpaceMultiblockEngine.encodeRefundItem(reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))));
            sameInst.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, rList);

            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts, scope, sameInst, "minecraft:overworld", pos);
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts, scope, sameInst, "minecraft:overworld", pos);
            check(SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(scope) == 2
                && receipts.getPendingFailedStubs().size() == 2,
                "R7 13d-i: Duplicate read-failed removal notices for same instance enqueue cleanly");

            blockSame.set(false);
            List<SpaceMultiblockEngine.RemovalDrops> retried = SpaceMultiblockEngine.retryPendingFailedRemovalsForScope(scope);
            int totalBooks = 0;
            for (SpaceMultiblockEngine.RemovalDrops rd : retried) {
                for (ItemStack st : rd.verifiedDrops()) if (st.is(Items.BOOK)) totalBooks += st.getCount();
            }
            check(totalBooks == 1
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(scope) == 0
                && receipts.getPendingFailedStubs().isEmpty(),
                "R7 13d-ii: Duplicate notices for same instance deduplicate on recovery -> exact 1 book (NEVER 2) & both stubs cleared");
        }

        // 13e (P1-2c): Entry #1 unloaded leaving persisted stub#1; Entry #2 at exact SAME pos enqueues stub#2 and
        // settles cleanly -> Entry #2 drops 1 book & clears ONLY stub#2, preserving stub#1 intact in SavedData!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            final Object scope = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receipts = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            AtomicBoolean block1 = new AtomicBoolean(true);
            AtomicBoolean block2 = new AtomicBoolean(true);

            MemStore inst1 = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (block1.get()) throw new RuntimeException("unloaded inst1 read outage");
                    return super.getCustomData();
                }
            };
            inst1.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r7-13e-inst-1");
            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts, scope, inst1, "minecraft:overworld", pos);
            check(receipts.getPendingFailedStubs().size() == 1, "R7 13e-i: First failed removal persists stub#1");
            String stubKey1 = receipts.getPendingFailedStubs().keySet().iterator().next();

            // Dimension unload evicts inst1 from memory while keeping stub#1 in receipts
            SpaceMultiblockEngine.retryAndEvictPendingFailedRemovalsForDimension(scope, "minecraft:overworld");
            check(SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(scope) == 0
                && receipts.getPendingFailedStubs().containsKey(stubKey1),
                "R7 13e-ii: Dimension unload frees inst1 from memory while retaining stub#1");

            // Second machine at exact SAME pos fails read, gets distinct stub#2, then recovers and settles
            MemStore inst2 = new MemStore("minecraft:overworld") {
                @Override public CompoundTag getCustomData() {
                    if (block2.get()) throw new RuntimeException("inst2 read outage");
                    return super.getCustomData();
                }
            };
            inst2.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r7-13e-inst-2");
            net.minecraft.nbt.ListTag r2 = new net.minecraft.nbt.ListTag();
            r2.add(SpaceMultiblockEngine.encodeRefundItem(reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))));
            inst2.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, r2);

            SpaceMultiblockEngine.settleNonCancelableRemoval(reg, null, receipts, scope, inst2, "minecraft:overworld", pos);
            check(receipts.getPendingFailedStubs().size() == 2 && receipts.getPendingFailedStubs().containsKey(stubKey1),
                "R7 13e-iii: Second same-pos machine creates distinct stub#2 alongside stub#1");

            block2.set(false);
            List<SpaceMultiblockEngine.RemovalDrops> settled2 = SpaceMultiblockEngine.retryPendingFailedRemovalsForScope(scope);
            int books2 = 0;
            for (SpaceMultiblockEngine.RemovalDrops rd : settled2) {
                for (ItemStack st : rd.verifiedDrops()) if (st.is(Items.BOOK)) books2 += st.getCount();
            }
            check(settled2.size() == 1 && books2 == 1
                && SpaceMultiblockEngine.getPendingFailedRemovalCountForScope(scope) == 0
                && receipts.getPendingFailedStubs().size() == 1
                && receipts.getPendingFailedStubs().containsKey(stubKey1),
                "R7 13e-iv: Settling inst2 drops 1 book and removes ONLY stub#2, preserving unloaded stub#1 intact");
        }

        // 13f (M2.3 R8 P2 closed in 0.16.0): Same-server-scope bidirectional reconciliation for null <-> receipts
        // strictly yields 1+0 in BOTH directions (null -> receipts AND receipts -> null) while keeping independent saves 1+1!
        {
            SpaceMultiblockEngine.clearRuntimeDiagnostics();
            final Object sameServer = new Object();
            final Object otherServer = new Object();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receiptsSame = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();
            SpaceMultiblockEngine.SpaceRemovalReceiptData receiptsOther = SpaceMultiblockEngine.SpaceRemovalReceiptData.createForTest();

            // Direction 1: null first -> receipts recovers on SAME server -> 1+0 (and mirrored into receiptsSame!)
            MemStore s1 = new MemStore("minecraft:overworld");
            s1.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r8-p2-dir1-inst");
            net.minecraft.nbt.ListTag rl1 = new net.minecraft.nbt.ListTag();
            rl1.add(SpaceMultiblockEngine.encodeRefundItem(reg, SpaceMultiblockEngine.RefundItemEntry.ofValid(new ItemStack(Items.BOOK, 1))));
            s1.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, rl1);
            CompoundTag snap1 = s1.tag.copy();
            s1.onBeforeWrite = () -> { throw new RuntimeException("clear refused"); };
            SpaceMultiblockEngine.RemovalDrops d1a = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, null, sameServer, s1, "minecraft:overworld", pos
            );
            s1.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops d1b = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receiptsSame, sameServer, s1, "minecraft:overworld", pos
            );
            int b1a = 0, b1b = 0;
            for (ItemStack st : d1a.verifiedDrops()) if (st.is(Items.BOOK)) b1a += st.getCount();
            for (ItemStack st : d1b.verifiedDrops()) if (st.is(Items.BOOK)) b1b += st.getCount();
            check(b1a == 1 && b1b == 0 && receiptsSame.isSettled(d1a.settlementKey()),
                "R8 P2 13f-i: Same-server null -> receipts yields exact 1+0 and mirrors settled key into receipts");

            // Direction 2: receipts first -> null temporary fallback on SAME server -> 1+0!
            MemStore s2 = new MemStore("minecraft:overworld");
            s2.tag.putString(SpaceMultiblockEngine.NBT_INSTANCE_ID, "r8-p2-dir2-inst");
            s2.tag.put(SpaceMultiblockEngine.NBT_REFUND_ITEMS, rl1.copy());
            s2.onBeforeWrite = () -> { throw new RuntimeException("clear refused"); };
            SpaceMultiblockEngine.RemovalDrops d2a = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receiptsSame, sameServer, s2, "minecraft:overworld", pos
            );
            s2.onBeforeWrite = null;
            SpaceMultiblockEngine.RemovalDrops d2b = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, null, sameServer, s2, "minecraft:overworld", pos
            );
            int b2a = 0, b2b = 0;
            for (ItemStack st : d2a.verifiedDrops()) if (st.is(Items.BOOK)) b2a += st.getCount();
            for (ItemStack st : d2b.verifiedDrops()) if (st.is(Items.BOOK)) b2b += st.getCount();
            check(b2a == 1 && b2b == 0,
                "R8 P2 13f-ii: Same-server receipts -> null yields exact 1+0");

            // Independent save on otherServer with identical snap1 STILL gets 1!
            MemStore sOther = new MemStore("minecraft:overworld");
            sOther.tag = snap1.copy();
            SpaceMultiblockEngine.RemovalDrops dOther = SpaceMultiblockEngine.settleNonCancelableRemoval(
                reg, null, receiptsOther, otherServer, sOther, "minecraft:overworld", pos
            );
            int bOther = 0;
            for (ItemStack st : dOther.verifiedDrops()) if (st.is(Items.BOOK)) bOther += st.getCount();
            check(bOther == 1 && receiptsOther.isSettled(dOther.settlementKey()),
                "R8 P2 13f-iii: Independent otherServer with identical NBT still yields 1+1 cleanly");
        }
    }

    private static void testSuite14_MultiPlanetL2DimensionDiagnostic(HolderLookup.Provider reg, BlockPos pos) {
        SpaceMultiblockEngine.clearRuntimeDiagnostics();
        SpaceMultiblockEngine.clearAllRecipes();
        SpaceMultiblockEngine.registerRecipe(
            "test:l2/moon", SpaceMultiblockEngine.ID_MOON_RABBIT.toString(), "ad_astra:moon",
            List.of("minecraft:cobblestone|64"), List.of(), List.of("minecraft:water|1000"),
            List.of("minecraft:iron_ingot|2"), 16384L, 5, null, 5
        );
        SpaceMultiblockEngine.registerRecipe(
            "test:l2/mars", SpaceMultiblockEngine.ID_MOON_RABBIT.toString(), "ad_astra:mars",
            List.of("minecraft:red_sand|64"), List.of(), List.of("minecraft:water|1000"),
            List.of("minecraft:gold_ingot|2"), 32768L, 5, null, 5
        );

        // 1) Idle on Moon -> STATUS_IDLE (NOT STATUS_WRONG_DIM!)
        MemStore moonStore = new MemStore("ad_astra:moon");
        ItemStackHandler in = new ItemStackHandler(4);
        ItemStackHandler out = new ItemStackHandler(4);
        MemFluid water = new MemFluid(new FluidStack(Fluids.WATER, 4000), 8000);
        MemEnergy fe = new MemEnergy(10_000_000L, 10_000_000L, 100_000L);
        int stMoonIdle = SpaceMultiblockEngine.tickEngine(
            reg, null, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "ad_astra:moon", 0L, moonStore,
            List.of(in), List.of(), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
        );
        check(stMoonIdle == SpaceMultiblockEngine.STATUS_IDLE,
            "S14-1: Multi-planet L2 idle on Moon returns STATUS_IDLE (not STATUS_WRONG_DIM)");

        // 2) Idle on Mars -> STATUS_IDLE
        MemStore marsStore = new MemStore("ad_astra:mars");
        int stMarsIdle = SpaceMultiblockEngine.tickEngine(
            reg, null, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "ad_astra:mars", 0L, marsStore,
            List.of(in), List.of(), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
        );
        check(stMarsIdle == SpaceMultiblockEngine.STATUS_IDLE,
            "S14-2: Multi-planet L2 idle on Mars returns STATUS_IDLE");

        // 3) Idle on Overworld -> STATUS_WRONG_DIM (no planet recipe matches Overworld)
        MemStore owStore = new MemStore("minecraft:overworld");
        int stOwIdle = SpaceMultiblockEngine.tickEngine(
            reg, null, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "minecraft:overworld", 0L, owStore,
            List.of(in), List.of(), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
        );
        check(stOwIdle == SpaceMultiblockEngine.STATUS_WRONG_DIM,
            "S14-3: Multi-planet L2 on Overworld returns STATUS_WRONG_DIM");

        // 4) On Moon with Mars inputs loaded -> STATUS_WRONG_DIM (helpful wrong-planet feedback!)
        in.setStackInSlot(0, new ItemStack(Items.RED_SAND, 64));
        int stMoonMarsInput = SpaceMultiblockEngine.tickEngine(
            reg, null, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "ad_astra:moon", 5L, moonStore,
            List.of(in), List.of(), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
        );
        check(stMoonMarsInput == SpaceMultiblockEngine.STATUS_WRONG_DIM,
            "S14-4: Multi-planet L2 on Moon holding Mars inputs returns STATUS_WRONG_DIM");

        // 5) On Mars with Mars inputs -> STATUS_RUNNING -> delivers 2x Gold Ingot!
        int stMarsRun = SpaceMultiblockEngine.tickEngine(
            reg, null, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "ad_astra:mars", 10L, marsStore,
            List.of(in), List.of(), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
        );
        check(stMarsRun == SpaceMultiblockEngine.STATUS_RUNNING,
            "S14-5: Multi-planet L2 on Mars starts Mars recipe");
        for (int t = 11; t <= 18; t++) {
            SpaceMultiblockEngine.tickEngine(
                reg, null, SpaceMultiblockEngine.ID_MOON_RABBIT, pos, "ad_astra:mars", t, marsStore,
                List.of(in), List.of(), List.of(out), List.of(water), List.of(), List.of(), List.of(fe), false
            );
        }
        check(countItem(out, Items.GOLD_INGOT) == 2 && water.fluid.getAmount() == 3000,
            "S14-6: Multi-planet L2 on Mars completes and delivers 2x Mars output");
    }
}
