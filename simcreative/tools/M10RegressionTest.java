import com.cmnh.curvymagic.bridge.GreenhousePlantingManager;
import com.cmnh.curvymagic.bridge.GreenhousePlantingManager.MigrationResult;
import com.cmnh.curvymagic.bridge.GreenhousePlantingManager.TileSlot;
import com.cmnh.curvymagic.bridge.GreenhouseVisualSync;
import com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge;
import com.cmnh.curvymagic.client.AdaptiveHatchRenderer;
import com.cmnh.curvymagic.client.CmnhModernUITheme;
import com.cmnh.curvymagic.client.CurvyMagicClient;
import com.cmnh.curvymagic.client.MultiblockEffectsRenderer;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.BeamSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.LodTier;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.MachineEffectSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.MovingPartSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.VisualState;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager.RelativeSide;
import com.cmnh.curvymagic.sideconfig.Mbd2SideConfigUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.Property;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.utils.data.BlockInfo;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.api.pattern.BlockPattern;
import com.lowdragmc.mbd2.api.pattern.FactoryBlockPattern;
import com.lowdragmc.mbd2.api.pattern.Predicates;
import com.lowdragmc.mbd2.api.pattern.TraceabilityPredicate;
import com.lowdragmc.mbd2.common.trait.item.ItemHandlerWrapper;
import com.lowdragmc.mbd2.common.trait.item.LargeItemStackTransfer;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Offline JVM regression suite for v0.2.0 10.4 (CMNHcore 0.17.1):
 *   Suite 1: Square full-farmland greenhouse layout (25 / 49 / 81) & hydration offsets
 *   Suite 2: Lossless migration, P1-1 abnormal NBT fail-closed & UI lock, P1-2 per-slot verify & WAL recovery,
 *            P1-3 external pipe / hopper / quick-move out-of-range slot rejection
 *   Suite 3: MultiblockEffectsSpec embedded frozen JSON, P1-4 idle=0 visibility (14 parts), 13 block surfaces,
 *            X->Y->Z Euler rotation matrix verification, 4-facing basis, AABB, LOD & state machine
 *   Suite 4: AdaptiveHatchRenderer 16-controller shell camouflage mapping
 *   Suite 5: Mbd2ShapeInfoBridge strict registry & zero-hatch preview
 *   Suite 6: P0-1 Real RenderBuffers(1) vertex submission (all 11x2=22 MultiblockEffectsRenderer combos +
 *            RegisterRenderBuffersEvent + locked GreenhouseCropRenderer 3-tier interleaved buffer check + PoseStack safety)
 */
public final class M10RegressionTest {
    private static final String EXPECTED_FX_SHA256 =
        "bf2f3e2cd797877c30d66f2b11f7a1769a87b7d034b57ed63a82dfdeb03675be";

    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAIL: " + msg);
        }
        passed++;
    }

    private static void checkApprox(double actual, double expected, double eps, String msg) {
        if (Math.abs(actual - expected) > eps) {
            throw new AssertionError("FAIL: " + msg + " (actual=" + actual + ", expected=" + expected + ")");
        }
        passed++;
    }

    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        ModList.of(List.of(), List.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        runSuite1SquareGreenhouseLayout();
        runSuite2GreenhouseMigrationAndBounds();
        runSuite3MultiblockEffectsSpec();
        runSuite4AdaptiveHatchShellMapping();
        runSuite5Mbd2BridgeStrictPreview();
        runSuite6RealRenderBuffersVertexSubmission();
        runSuite7PlantingSideConfigAndTheme();

        System.out.println("M10RegressionTest PASS: " + passed + " assertions verified.");
    }

    // ── Suite 1: Square Full-Farmland Greenhouse Layout (25 / 49 / 81) ──

    private static void runSuite1SquareGreenhouseLayout() {
        check(GreenhousePlantingManager.SMALL_SLOT_COUNT == 25, "SMALL_SLOT_COUNT == 25");
        check(GreenhousePlantingManager.MEDIUM_SLOT_COUNT == 49, "MEDIUM_SLOT_COUNT == 49");
        check(GreenhousePlantingManager.LARGE_SLOT_COUNT == 81, "LARGE_SLOT_COUNT == 81");
        check(GreenhousePlantingManager.TILE_SLOTS.length == 81, "TILE_SLOTS.length == 81");

        Set<String> seenCoords = new HashSet<>();
        for (int i = 0; i < 81; i++) {
            TileSlot ts = GreenhousePlantingManager.TILE_SLOTS[i];
            check(ts.index() == i, "slot index sequential at " + i);
            int expectedTier = i < 25 ? 1 : (i < 49 ? 2 : 3);
            check(ts.minGhTier() == expectedTier, "tier at slot " + i);
            int maxAbs = Math.max(Math.abs(ts.gx()), Math.abs(ts.gy()));
            if (expectedTier == 1) check(maxAbs <= 2, "tier 1 within 5x5 at " + i);
            else if (expectedTier == 2) check(maxAbs == 3, "tier 2 on 7x7 ring at " + i);
            else check(maxAbs == 4, "tier 3 on 9x9 ring at " + i);
            check(GreenhousePlantingManager.slotIndexAt(ts.gx(), ts.gy()) == i, "slotIndexAt round-trip " + i);
            check(GreenhousePlantingManager.minTierAt(ts.gx(), ts.gy()) == expectedTier, "minTierAt round-trip " + i);
            seenCoords.add(ts.gx() + "," + ts.gy());
        }
        check(seenCoords.size() == 81, "all 81 coordinates unique");
        TileSlot last = GreenhousePlantingManager.TILE_SLOTS[80];
        check(last.gx() == 4 && last.gy() == 4 && last.minGhTier() == 3, "slot 80 is (4,4) tier 3");
        check(GreenhousePlantingManager.slotIndexAt(0, 0) == 12, "center (0,0) is slot 12");

        int[] expectedLegacyToSquare = {
            1, 2, 3, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 21, 22, 23,
            27, 28, 29, 0, 4, 34, 35, 36, 37, 38, 39, 20, 24, 44, 45, 46,
            52, 53, 54, 25, 26, 30, 31, 32, 33, 62, 63, 64, 65, 66, 67, 40, 41, 42, 43, 47, 48, 75, 76, 77
        };
        check(GreenhousePlantingManager.LEGACY_TO_SQUARE.length == expectedLegacyToSquare.length,
            "LEGACY_TO_SQUARE length == 61");
        Set<Integer> mappedTargets = new HashSet<>();
        for (int oldIdx = 0; oldIdx < 61; oldIdx++) {
            int newIdx = GreenhousePlantingManager.LEGACY_TO_SQUARE[oldIdx];
            check(newIdx == expectedLegacyToSquare[oldIdx], "LEGACY_TO_SQUARE[" + oldIdx + "] matches frozen H3 map");
            check(mappedTargets.add(newIdx), "unique mapped target for old " + oldIdx);
        }
        check(GreenhousePlantingManager.LEGACY_TO_SQUARE[10] == 12, "legacy center (10) -> square center (12)");

        check(GreenhouseVisualSync.soilOffsetsForTier(1).length == 25, "hydration tier 1 == 25");
        check(GreenhouseVisualSync.soilOffsetsForTier(2).length == 49, "hydration tier 2 == 49");
        check(GreenhouseVisualSync.soilOffsetsForTier(3).length == 81, "hydration tier 3 == 81");
    }

    // ── Suite 2: Migration, P1-1 Abnormal NBT, P1-2 Per-Slot Verify & WAL, P1-3 Bounded Insertion ──

    private static void runSuite2GreenhouseMigrationAndBounds() {
        // 2a. Brand-new empty hatch & 61-slot full legacy hatch with DataComponents
        ItemStackHandler emptyHatch = new ItemStackHandler(81);
        CompoundTag emptyTag = new CompoundTag();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(emptyHatch, emptyTag) == MigrationResult.MIGRATED,
            "empty hatch migrates cleanly");
        check(emptyTag.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE)
            .getInt(GreenhousePlantingManager.KEY_LAYOUT_VER) == GreenhousePlantingManager.LAYOUT_VERSION_SQUARE,
            "empty hatch stamped layout_ver=2");
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(emptyHatch, emptyTag) == MigrationResult.ALREADY_CURRENT,
            "empty hatch second call idempotent");

        Item[] seeds = {Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS};
        ItemStackHandler legacyHatch = new ItemStackHandler(81);
        for (int oldIdx = 0; oldIdx < 61; oldIdx++) {
            ItemStack st = new ItemStack(seeds[oldIdx % seeds.length], 1);
            st.set(DataComponents.CUSTOM_NAME, Component.literal("legacy_slot_" + oldIdx));
            legacyHatch.setStackInSlot(oldIdx, st);
        }
        CompoundTag legacyTag = new CompoundTag();
        CompoundTag cfg = new CompoundTag();
        cfg.putInt(GreenhousePlantingManager.KEY_CUR_TIER, 3);
        cfg.putInt(GreenhousePlantingManager.KEY_LAST_TIER, 3);
        legacyTag.put(GreenhousePlantingManager.TAG_PLANTING_STATE, cfg);

        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(legacyHatch, legacyTag) == MigrationResult.MIGRATED,
            "61-slot legacy hatch migrates");
        int nonEmptyAfter = 0;
        for (int i = 0; i < 81; i++) {
            if (!legacyHatch.getStackInSlot(i).isEmpty()) nonEmptyAfter++;
        }
        check(nonEmptyAfter == 61, "exact 61 items preserved after migration");
        for (int oldIdx = 0; oldIdx < 61; oldIdx++) {
            int newIdx = GreenhousePlantingManager.LEGACY_TO_SQUARE[oldIdx];
            ItemStack migrated = legacyHatch.getStackInSlot(newIdx);
            check(!migrated.isEmpty() && migrated.getItem() == seeds[oldIdx % seeds.length],
                "item preserved at mapped slot " + newIdx);
            Component cname = migrated.get(DataComponents.CUSTOM_NAME);
            check(cname != null && ("legacy_slot_" + oldIdx).equals(cname.getString()),
                "DataComponents preserved at mapped slot " + newIdx);
        }
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(legacyHatch, legacyTag) == MigrationResult.ALREADY_CURRENT,
            "migrated hatch second call returns ALREADY_CURRENT");
        check(!GreenhousePlantingManager.isHatchMigrationLocked(legacyTag), "clean migrated hatch is unlocked");

        // 2b. P1-1 Abnormal NBT fail-closed: cmnh_gh_tile_runs:[5] & cmnh_plant_cfg:{layout_ver:2b}
        CompoundTag intListCtrl = new CompoundTag();
        ListTag badIntList = new ListTag();
        badIntList.add(IntTag.valueOf(5));
        intListCtrl.put(GreenhousePlantingManager.TAG_TILE_RUNS, badIntList);
        CompoundTag intListBefore = intListCtrl.copy();
        check(GreenhousePlantingManager.migrateControllerRunsIfNeeded(intListCtrl) == MigrationResult.FAILED_CLOSED,
            "P1-1: cmnh_gh_tile_runs:[5] returns FAILED_CLOSED");
        check(intListCtrl.equals(intListBefore),
            "P1-1: cmnh_gh_tile_runs:[5] leaves original NBT completely untouched (no silent overwrite or v2 stamp)");

        ItemStackHandler byteVerHatch = new ItemStackHandler(81);
        byteVerHatch.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 1));
        CompoundTag byteVerTag = new CompoundTag();
        CompoundTag byteCfg = new CompoundTag();
        byteCfg.put(GreenhousePlantingManager.KEY_LAYOUT_VER, ByteTag.valueOf((byte) 2));
        byteVerTag.put(GreenhousePlantingManager.TAG_PLANTING_STATE, byteCfg);
        CompoundTag byteVerBefore = byteVerTag.copy();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(byteVerHatch, byteVerTag) == MigrationResult.FAILED_CLOSED,
            "P1-1: layout_ver:2b returns FAILED_CLOSED");
        check(byteVerTag.equals(byteVerBefore), "P1-1: layout_ver:2b NBT untouched");
        check(byteVerHatch.getStackInSlot(0).is(Items.WHEAT_SEEDS) && byteVerHatch.getStackInSlot(1).isEmpty(),
            "P1-1: slot 0 wheat NOT moved to slot 1 on layout_ver:2b");
        check(GreenhousePlantingManager.isHatchMigrationLocked(byteVerTag),
            "P1-1: layout_ver:2b sets migration lock");
        // Locked UI slot rejects both placement and pickup
        IItemHandlerModifiable lockedHandler = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 81, () -> GreenhousePlantingManager.isHatchMigrationLocked(byteVerTag), byteVerHatch
        );
        Slot lockedSlot = GreenhousePlantingManager.createGuardedPlantingSlot(
            lockedHandler, 0, () -> 81, () -> GreenhousePlantingManager.isHatchMigrationLocked(byteVerTag)
        );
        check(!lockedSlot.mayPlace(new ItemStack(Items.CARROT, 1)), "P1-1: FAILED_CLOSED UI slot rejects mayPlace");
        check(!lockedSlot.mayPickup(null), "P1-1: FAILED_CLOSED UI slot rejects mayPickup");
        check(lockedHandler.insertItem(0, new ItemStack(Items.CARROT, 1), false).is(Items.CARROT),
            "P1-1: FAILED_CLOSED handler rejects insertItem");
        check(lockedHandler.extractItem(0, 1, false).isEmpty(),
            "P1-1: FAILED_CLOSED handler rejects extractItem");

        // 2c. P1-2 Per-slot content verification (mutating wheat -> carrot same count MUST be rejected & rolled back)
        ItemStackHandler tamperingHatch = new ItemStackHandler(81) {
            boolean tamperArmed = true;
            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                if (tamperArmed && slot == 1 && stack.is(Items.WHEAT_SEEDS)) {
                    tamperArmed = false;
                    super.setStackInSlot(slot, new ItemStack(Items.CARROT, stack.getCount()));
                    return;
                }
                super.setStackInSlot(slot, stack);
            }
        };
        tamperingHatch.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 1));
        CompoundTag tamperTag = new CompoundTag();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(tamperingHatch, tamperTag) == MigrationResult.FAILED_CLOSED,
            "P1-2: same-count item swap (wheat->carrot) at slot 1 is rejected with FAILED_CLOSED");
        check(tamperingHatch.getStackInSlot(0).is(Items.WHEAT_SEEDS) && tamperingHatch.getStackInSlot(1).isEmpty(),
            "P1-2: tampered migration rolls back cleanly to slot 0 wheat");
        check(!tamperTag.contains(GreenhousePlantingManager.TAG_PLANTING_STATE)
            || !tamperTag.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).contains(GreenhousePlantingManager.KEY_LAYOUT_VER),
            "P1-2: tampered migration does NOT stamp layout_ver=2");

        // 2d. P1-2 Persistent WAL recovery when slot 0 clears, then ALL subsequent writes (slot 1+ AND rollback slot 0!) fail
        AtomicInteger remainingWritesBeforeOutage = new AtomicInteger(Integer.MAX_VALUE);
        ItemStackHandler doubleFaultHatch = new ItemStackHandler(81) {
            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                int rem = remainingWritesBeforeOutage.get();
                if (rem <= 0) {
                    throw new RuntimeException("persistent storage write outage at slot " + slot);
                }
                if (rem != Integer.MAX_VALUE) {
                    remainingWritesBeforeOutage.decrementAndGet();
                }
                super.setStackInSlot(slot, stack);
            }
        };
        ItemStack w0 = new ItemStack(Items.WHEAT_SEEDS, 1);
        w0.set(DataComponents.CUSTOM_NAME, Component.literal("precious_seed_0"));
        ItemStack c10 = new ItemStack(Items.CARROT, 1);
        c10.set(DataComponents.CUSTOM_NAME, Component.literal("precious_seed_10"));
        doubleFaultHatch.setStackInSlot(0, w0);
        doubleFaultHatch.setStackInSlot(10, c10);
        // Allow exactly 1 write (clearing slot 0), then fail slot 1 AND rollback slot 0 so BOTH slot 0 & 1 are empty!
        remainingWritesBeforeOutage.set(1);

        CompoundTag walTag = new CompoundTag();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(doubleFaultHatch, walTag) == MigrationResult.FAILED_CLOSED,
            "P1-2: write+rollback outage returns FAILED_CLOSED");
        check(GreenhousePlantingManager.isHatchMigrationLocked(walTag),
            "P1-2: outage retains persisted WAL lock");
        check(walTag.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).contains(GreenhousePlantingManager.KEY_MIGRATION_WAL),
            "P1-2: persisted pre-migration WAL snapshot kept in NBT");
        // Verify BOTH slot 0 and slot 1 are empty in live storage yet WAL still holds full pre-migration snapshot
        check(doubleFaultHatch.getStackInSlot(0).isEmpty() && doubleFaultHatch.getStackInSlot(1).isEmpty(),
            "P1-2: confirms slot 0 & 1 are both empty after interrupted write + failed rollback");

        // Storage recovers -> retry MUST recover BOTH seeds losslessly from WAL without duplication
        remainingWritesBeforeOutage.set(Integer.MAX_VALUE);
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(doubleFaultHatch, walTag) == MigrationResult.MIGRATED,
            "P1-2: retry after storage recovery completes MIGRATED from WAL");
        int recoveredCount = 0;
        for (int i = 0; i < 81; i++) {
            if (!doubleFaultHatch.getStackInSlot(i).isEmpty()) recoveredCount++;
        }
        check(recoveredCount == 2, "P1-2: exact 2 seeds recovered (zero loss, zero duplication)");
        check(doubleFaultHatch.getStackInSlot(1).is(Items.WHEAT_SEEDS)
            && "precious_seed_0".equals(doubleFaultHatch.getStackInSlot(1).get(DataComponents.CUSTOM_NAME).getString()),
            "P1-2: seed 0 recovered to square slot 1 with intact components");
        check(doubleFaultHatch.getStackInSlot(12).is(Items.CARROT)
            && "precious_seed_10".equals(doubleFaultHatch.getStackInSlot(12).get(DataComponents.CUSTOM_NAME).getString()),
            "P1-2: seed 10 recovered to square slot 12 with intact components");
        check(!GreenhousePlantingManager.isHatchMigrationLocked(walTag), "P1-2: WAL & lock cleared after verified recovery");
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(doubleFaultHatch, walTag) == MigrationResult.ALREADY_CURRENT,
            "P1-2: post-recovery second call idempotent");

        // 2e. P1-3 Real-time out-of-range slot rejection for external pipes, hoppers & UI Shift-click (H1=25, H2=49)
        AtomicInteger tierLimit = new AtomicInteger(25); // H1
        AtomicBoolean lockState = new AtomicBoolean(false);
        ItemStackHandler rawStorage = new ItemStackHandler(81) {
            @Override public int getSlotLimit(int slot) { return 1; }
        };
        IItemHandlerModifiable bounded = GreenhousePlantingManager.wrapPlantingItemHandler(
            tierLimit::get, lockState::get, rawStorage
        );
        // Fill all 25 slots of H1
        for (int i = 0; i < 25; i++) {
            ItemStack rem = ItemHandlerHelper.insertItemStacked(bounded, new ItemStack(Items.WHEAT_SEEDS, 1), false);
            check(rem.isEmpty(), "P1-3 H1 accepts seed #" + i);
        }
        // 26th seed on H1: simulate=true AND simulate=false MUST return full item untouched, slot 25 empty
        ItemStack seed26 = new ItemStack(Items.CARROT, 1);
        check(ItemHandlerHelper.insertItemStacked(bounded, seed26.copy(), true).is(Items.CARROT),
            "P1-3 H1 simulate=true rejects 26th seed");
        check(ItemHandlerHelper.insertItemStacked(bounded, seed26.copy(), false).is(Items.CARROT),
            "P1-3 H1 simulate=false rejects 26th seed (stays in pipe source)");
        check(rawStorage.getStackInSlot(25).isEmpty(), "P1-3 H1 slot 25 stays empty");
        check(!bounded.isItemValid(25, seed26), "P1-3 H1 isItemValid(25) == false");
        Slot h1Slot25 = GreenhousePlantingManager.createGuardedPlantingSlot(bounded, 25, tierLimit::get, lockState::get);
        check(!h1Slot25.mayPlace(seed26), "P1-3 H1 UI Slot(25).mayPlace == false (blocks Shift-click)");

        // Upgrade to H2 (49): fills 25..48, rejects 50th seed!
        tierLimit.set(49);
        for (int i = 25; i < 49; i++) {
            ItemStack rem = ItemHandlerHelper.insertItemStacked(bounded, new ItemStack(Items.POTATO, 1), false);
            check(rem.isEmpty(), "P1-3 H2 accepts seed #" + i);
        }
        ItemStack seed50 = new ItemStack(Items.BEETROOT_SEEDS, 1);
        check(ItemHandlerHelper.insertItemStacked(bounded, seed50.copy(), true).is(Items.BEETROOT_SEEDS),
            "P1-3 H2 simulate=true rejects 50th seed");
        check(ItemHandlerHelper.insertItemStacked(bounded, seed50.copy(), false).is(Items.BEETROOT_SEEDS),
            "P1-3 H2 simulate=false rejects 50th seed (stays in pipe source)");
        check(rawStorage.getStackInSlot(49).isEmpty(), "P1-3 H2 slot 49 stays empty");
        Slot h2Slot49 = GreenhousePlantingManager.createGuardedPlantingSlot(bounded, 49, tierLimit::get, lockState::get);
        check(!h2Slot49.mayPlace(seed50), "P1-3 H2 UI Slot(49).mayPlace == false");

        // Downgrade H2 -> H1: excess seeds in 25..48 remain extractable from rawStorage for safe return!
        tierLimit.set(25);
        int returnedOnDowngrade = 0;
        for (int i = 25; i < 81; i++) {
            ItemStack ex = rawStorage.extractItem(i, 64, false);
            if (!ex.isEmpty()) returnedOnDowngrade++;
        }
        check(returnedOnDowngrade == 24, "P1-3 downgrade safely extracts all 24 excess seeds from slots 25..48");

        // 2f. 0.17.2 Pre-first-tick migration race guards & multi-slot same-seed pipe insertion
        // (1) Fresh H3 hatch (no layout_ver yet, before first tick) + external pipe insert into slot 80 ->
        //     ensureReadyForMutation stamps layout_ver=2 BEFORE writing slot 80 -> subsequent tick ALREADY_CURRENT
        //     (zero FAILED_CLOSED lock) -> downgrade H3->H1 cleanly returns slot 80 seed!
        ItemStackHandler freshH3Storage = new ItemStackHandler(81) {
            @Override public int getSlotLimit(int slot) { return 1; }
        };
        CompoundTag freshH3Tag = new CompoundTag();
        AtomicInteger freshH3Limit = new AtomicInteger(81);
        IItemHandlerModifiable freshH3External = GreenhousePlantingManager.wrapPlantingItemHandler(
            freshH3Limit::get,
            () -> GreenhousePlantingManager.isHatchMigrationLocked(freshH3Tag),
            () -> GreenhousePlantingManager.migrateHatchInventoryIfNeeded(freshH3Storage, freshH3Tag) != MigrationResult.FAILED_CLOSED
                && !GreenhousePlantingManager.isHatchMigrationLocked(freshH3Tag),
            freshH3Storage
        );
        ItemStack remSlot80 = freshH3External.insertItem(80, new ItemStack(Items.WHEAT_SEEDS, 1), false);
        check(remSlot80.isEmpty(), "0.17.2 race #1: fresh H3 pre-first-tick insert to slot 80 succeeds");
        check(freshH3Storage.getStackInSlot(80).is(Items.WHEAT_SEEDS), "0.17.2 race #1: slot 80 holds wheat_seeds");
        check(freshH3Tag.contains(GreenhousePlantingManager.TAG_PLANTING_STATE)
            && freshH3Tag.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).getInt(GreenhousePlantingManager.KEY_LAYOUT_VER) == 2,
            "0.17.2 race #1: layout_ver=2 stamped synchronously before slot 80 write");
        check(!GreenhousePlantingManager.isHatchMigrationLocked(freshH3Tag), "0.17.2 race #1: hatch remains unlocked");
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(freshH3Storage, freshH3Tag) == MigrationResult.ALREADY_CURRENT,
            "0.17.2 race #1: next tick migration returns ALREADY_CURRENT (no FAILED_CLOSED)");
        // Downgrade H3 -> H1: slot 80 is outside [0..24] and MUST be extracted cleanly
        freshH3Limit.set(25);
        int h3ToH1Returned = 0;
        for (int i = 25; i < 81; i++) {
            ItemStack ex = freshH3Storage.extractItem(i, 64, false);
            if (!ex.isEmpty()) h3ToH1Returned += ex.getCount();
        }
        check(h3ToH1Returned == 1 && freshH3Storage.getStackInSlot(80).isEmpty(),
            "0.17.2 race #1: H3->H1 downgrade cleanly returns slot 80 seed");

        // (2) Legacy unmigrated hatch (with legacy seeds in 0 & 10, no layout_ver) + pre-first-tick external insert ->
        //     migrates legacy seeds FIRST (0->1, 10->12, layout_ver=2), then executes external insert with zero loss!
        ItemStackHandler legacyRaceStorage = new ItemStackHandler(81) {
            @Override public int getSlotLimit(int slot) { return 1; }
        };
        ItemStack leg0 = new ItemStack(Items.WHEAT_SEEDS, 1);
        leg0.set(DataComponents.CUSTOM_NAME, Component.literal("legacy_race_0"));
        ItemStack leg10 = new ItemStack(Items.CARROT, 1);
        leg10.set(DataComponents.CUSTOM_NAME, Component.literal("legacy_race_10"));
        legacyRaceStorage.setStackInSlot(0, leg0);
        legacyRaceStorage.setStackInSlot(10, leg10);
        CompoundTag legacyRaceTag = new CompoundTag();
        IItemHandlerModifiable legacyRaceExternal = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 81,
            () -> GreenhousePlantingManager.isHatchMigrationLocked(legacyRaceTag),
            () -> GreenhousePlantingManager.migrateHatchInventoryIfNeeded(legacyRaceStorage, legacyRaceTag) != MigrationResult.FAILED_CLOSED
                && !GreenhousePlantingManager.isHatchMigrationLocked(legacyRaceTag),
            legacyRaceStorage
        );
        ItemStack remLegNew = legacyRaceExternal.insertItem(20, new ItemStack(Items.POTATO, 1), false);
        check(remLegNew.isEmpty(), "0.17.2 race #2: pre-first-tick insert to empty slot 20 succeeds after migration");
        check(legacyRaceTag.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).getInt(GreenhousePlantingManager.KEY_LAYOUT_VER) == 2,
            "0.17.2 race #2: legacy hatch stamped layout_ver=2");
        check(legacyRaceStorage.getStackInSlot(1).is(Items.WHEAT_SEEDS)
            && "legacy_race_0".equals(legacyRaceStorage.getStackInSlot(1).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.2 race #2: legacy slot 0 preserved at square slot 1");
        check(legacyRaceStorage.getStackInSlot(12).is(Items.CARROT)
            && "legacy_race_10".equals(legacyRaceStorage.getStackInSlot(12).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.2 race #2: legacy slot 10 preserved at square slot 12");
        check(legacyRaceStorage.getStackInSlot(20).is(Items.POTATO),
            "0.17.2 race #2: newly piped potato present at slot 20");
        check(legacyRaceStorage.getStackInSlot(0).isEmpty() && legacyRaceStorage.getStackInSlot(10).isEmpty(),
            "0.17.2 race #2: old legacy slots 0 & 10 cleared");
        int legacyRaceTotal = 0;
        for (int i = 0; i < 81; i++) {
            if (!legacyRaceStorage.getStackInSlot(i).isEmpty()) legacyRaceTotal++;
        }
        check(legacyRaceTotal == 3, "0.17.2 race #2: exact 3 seeds present (zero loss, zero overwrite)");

        // Collision subcase: legacy slot 0 migrates into slot 1; pre-first-tick external insert directly targeting slot 1
        // MUST migrate first and then reject overwriting slot 1!
        ItemStackHandler legacyCollideStorage = new ItemStackHandler(81) {
            @Override public int getSlotLimit(int slot) { return 1; }
        };
        legacyCollideStorage.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 1));
        CompoundTag legacyCollideTag = new CompoundTag();
        IItemHandlerModifiable legacyCollideExternal = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 81,
            () -> GreenhousePlantingManager.isHatchMigrationLocked(legacyCollideTag),
            () -> GreenhousePlantingManager.migrateHatchInventoryIfNeeded(legacyCollideStorage, legacyCollideTag) != MigrationResult.FAILED_CLOSED
                && !GreenhousePlantingManager.isHatchMigrationLocked(legacyCollideTag),
            legacyCollideStorage
        );
        ItemStack remCollide = legacyCollideExternal.insertItem(1, new ItemStack(Items.BEETROOT_SEEDS, 1), false);
        check(remCollide.is(Items.BEETROOT_SEEDS), "0.17.2 race #2b: colliding insert to migrated target slot 1 rejected");
        check(legacyCollideStorage.getStackInSlot(1).is(Items.WHEAT_SEEDS), "0.17.2 race #2b: legacy seed safely moved to slot 1");

        // (3) Malformed NBT hatch + pre-first-tick external insert/extract -> immediate FAILED_CLOSED rejection, NBT untouched!
        ItemStackHandler badNbtRaceStorage = new ItemStackHandler(81) {
            @Override public int getSlotLimit(int slot) { return 1; }
        };
        CompoundTag badNbtRaceTag = new CompoundTag();
        CompoundTag badNbtInner = new CompoundTag();
        badNbtInner.put(GreenhousePlantingManager.KEY_LAYOUT_VER, ByteTag.valueOf((byte) 2));
        badNbtRaceTag.put(GreenhousePlantingManager.TAG_PLANTING_STATE, badNbtInner);
        IItemHandlerModifiable badNbtRaceExternal = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 81,
            () -> GreenhousePlantingManager.isHatchMigrationLocked(badNbtRaceTag),
            () -> GreenhousePlantingManager.migrateHatchInventoryIfNeeded(badNbtRaceStorage, badNbtRaceTag) != MigrationResult.FAILED_CLOSED
                && !GreenhousePlantingManager.isHatchMigrationLocked(badNbtRaceTag),
            badNbtRaceStorage
        );
        check(badNbtRaceExternal.insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 1), false).is(Items.WHEAT_SEEDS),
            "0.17.2 race #3a: malformed layout_ver=2b rejects pre-first-tick insert");
        check(badNbtRaceStorage.getStackInSlot(0).isEmpty(), "0.17.2 race #3a: storage untouched");
        check(badNbtRaceTag.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).getTagType(GreenhousePlantingManager.KEY_LAYOUT_VER) == 1,
            "0.17.2 race #3a: malformed NBT untouched");

        // Pre-existing corrupt slot 80 item without layout_ver -> pre-first-tick insert & extract BOTH fail closed!
        ItemStackHandler corrupt80Storage = new ItemStackHandler(81) {
            @Override public int getSlotLimit(int slot) { return 1; }
        };
        corrupt80Storage.setStackInSlot(80, new ItemStack(Items.MELON_SEEDS, 1));
        CompoundTag corrupt80Tag = new CompoundTag();
        IItemHandlerModifiable corrupt80External = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 81,
            () -> GreenhousePlantingManager.isHatchMigrationLocked(corrupt80Tag),
            () -> GreenhousePlantingManager.migrateHatchInventoryIfNeeded(corrupt80Storage, corrupt80Tag) != MigrationResult.FAILED_CLOSED
                && !GreenhousePlantingManager.isHatchMigrationLocked(corrupt80Tag),
            corrupt80Storage
        );
        check(corrupt80External.insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 1), false).is(Items.WHEAT_SEEDS),
            "0.17.2 race #3b: unmigrated corrupt slot-80 hatch rejects pre-first-tick insert");
        check(corrupt80External.extractItem(80, 1, false).isEmpty(),
            "0.17.2 race #3b: unmigrated corrupt slot-80 hatch rejects pre-first-tick extract");
        check(corrupt80Storage.getStackInSlot(0).isEmpty() && corrupt80Storage.getStackInSlot(80).is(Items.MELON_SEEDS),
            "0.17.2 race #3b: corrupt storage untouched");
        check(!corrupt80Tag.contains(GreenhousePlantingManager.TAG_PLANTING_STATE),
            "0.17.2 race #3b: layout_ver NOT stamped");

        // (4) P2-1 Real MBD2 LargeItemStackTransfer + ItemHandlerWrapper(IO.IN) reverse semantics & 25/49/81 same-seed fill
        // Control check: MBD2 21.1.3 ItemHandlerWrapper with allowSameItems=true REJECTS 2nd identical wheat_seeds in slot 1!
        LargeItemStackTransfer ctrlMbdTransfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
        ItemHandlerWrapper ctrlTrueWrapper = new ItemHandlerWrapper(ctrlMbdTransfer, IO.IN, true);
        check(ItemHandlerHelper.insertItemStacked(ctrlTrueWrapper, new ItemStack(Items.WHEAT_SEEDS, 1), false).isEmpty(),
            "0.17.3 P2-1 control: MBD2 ItemHandlerWrapper(allowSameItems=true) accepts 1st wheat_seeds");
        ItemStack ctrl2nd = ItemHandlerHelper.insertItemStacked(ctrlTrueWrapper, new ItemStack(Items.WHEAT_SEEDS, 1), false);
        check(ctrl2nd.is(Items.WHEAT_SEEDS) && ctrl2nd.getCount() == 1,
            "0.17.3 P2-1 control: MBD2 21.1.3 ItemHandlerWrapper(allowSameItems=true) rejects 2nd identical wheat_seeds");

        // Production config: allowSameItems=false -> H1=25/25, H2=49/49, H3=81/81 same-seed fill + reject 26th/50th/82nd!
        for (int tierCap : new int[]{25, 49, 81}) {
            LargeItemStackTransfer mbdTransfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
            ItemHandlerWrapper mbdIn = new ItemHandlerWrapper(mbdTransfer, IO.IN, false);
            CompoundTag tag = new CompoundTag();
            IItemHandlerModifiable boundedIn = GreenhousePlantingManager.wrapPlantingItemHandler(
                () -> tierCap,
                () -> GreenhousePlantingManager.isHatchMigrationLocked(tag),
                () -> GreenhousePlantingManager.migrateHatchInventoryIfNeeded(mbdTransfer, tag) != MigrationResult.FAILED_CLOSED
                    && !GreenhousePlantingManager.isHatchMigrationLocked(tag),
                mbdIn
            );
            for (int i = 0; i < tierCap; i++) {
                ItemStack rem = ItemHandlerHelper.insertItemStacked(boundedIn, new ItemStack(Items.WHEAT_SEEDS, 1), false);
                check(rem.isEmpty(), "0.17.3 P2-1 cap=" + tierCap + " accepts identical wheat_seeds #" + i);
            }
            ItemStack overSim = ItemHandlerHelper.insertItemStacked(boundedIn, new ItemStack(Items.WHEAT_SEEDS, 1), true);
            ItemStack overReal = ItemHandlerHelper.insertItemStacked(boundedIn, new ItemStack(Items.WHEAT_SEEDS, 1), false);
            check(overSim.is(Items.WHEAT_SEEDS) && overSim.getCount() == 1,
                "0.17.3 P2-1 cap=" + tierCap + " simulate=true rejects seed #" + (tierCap + 1));
            check(overReal.is(Items.WHEAT_SEEDS) && overReal.getCount() == 1,
                "0.17.3 P2-1 cap=" + tierCap + " simulate=false rejects seed #" + (tierCap + 1) + " (stays in source)");
            for (int i = 0; i < tierCap; i++) {
                ItemStack st = mbdTransfer.getStackInSlot(i);
                check(st.is(Items.WHEAT_SEEDS) && st.getCount() == 1,
                    "0.17.3 P2-1 cap=" + tierCap + " slot " + i + " holds exact 1 wheat_seeds");
            }
            if (tierCap < 81) {
                check(mbdTransfer.getStackInSlot(tierCap).isEmpty(),
                    "0.17.3 P2-1 cap=" + tierCap + " overflow slot " + tierCap + " stays empty");
            }
        }

        // 2g. 0.17.3 P1-1 Unified runtime FAILED_CLOSED lock: real LargeItemStackTransfer(81,1) + real Slot.safeInsert(carrot x1),
        //     Shift-click quick-move, and UI reopen on empty customData + slot 61 wheat -> NEVER eats hand item or mutates NBT!
        LargeItemStackTransfer p11Transfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
        p11Transfer.setStackInSlot(61, new ItemStack(Items.WHEAT_SEEDS, 1));
        CompoundTag p11Custom = new CompoundTag(); // intentionally empty!
        AtomicBoolean p11RuntimeLock = new AtomicBoolean(false);
        java.util.function.BooleanSupplier p11LockSup = () ->
            GreenhousePlantingManager.isHatchMigrationLocked(p11Custom) || p11RuntimeLock.get();
        java.util.function.BooleanSupplier p11ReadySup = () -> {
            MigrationResult r = GreenhousePlantingManager.migrateHatchInventoryIfNeeded(p11Transfer, p11Custom);
            if (r == MigrationResult.FAILED_CLOSED) {
                p11RuntimeLock.set(true);
                return false;
            }
            p11RuntimeLock.set(false);
            return !GreenhousePlantingManager.isHatchMigrationLocked(p11Custom);
        };
        java.util.function.IntSupplier p11LimitSup = () -> p11LockSup.getAsBoolean() ? 0 : 81;
        IItemHandlerModifiable p11Bounded = GreenhousePlantingManager.wrapPlantingItemHandler(
            p11LimitSup, p11LockSup, p11ReadySup, p11Transfer
        );
        Slot p11Slot0 = GreenhousePlantingManager.createGuardedPlantingSlot(
            p11Bounded, 0, p11LimitSup, p11LockSup, p11ReadySup
        );
        ItemStack handCarrot = new ItemStack(Items.CARROT, 1);
        ItemStack afterSafeInsert = p11Slot0.safeInsert(handCarrot, 1);
        check(afterSafeInsert.is(Items.CARROT) && afterSafeInsert.getCount() == 1,
            "0.17.3 P1-1: Slot.safeInsert(carrot x1) NEVER eats hand item on empty-custom slot-61 FAILED_CLOSED");
        check(p11RuntimeLock.get(), "0.17.3 P1-1: runtime failure lock latched immediately");
        check(p11Transfer.getStackInSlot(0).isEmpty(), "0.17.3 P1-1: slot 0 stays empty");
        check(p11Transfer.getStackInSlot(61).is(Items.WHEAT_SEEDS) && p11Transfer.getStackInSlot(61).getCount() == 1,
            "0.17.3 P1-1: original slot 61 wheat preserved");
        check(p11Custom.isEmpty(), "0.17.3 P1-1: original abnormal empty customData untouched");
        check(!p11Slot0.mayPlace(new ItemStack(Items.CARROT, 1)), "0.17.3 P1-1: Slot.mayPlace == false");
        check(p11Slot0.getMaxStackSize() == 0, "0.17.3 P1-1: Slot.getMaxStackSize == 0");
        check(!p11Bounded.isItemValid(0, new ItemStack(Items.CARROT, 1)), "0.17.3 P1-1: isItemValid == false");
        check(p11Bounded.getSlotLimit(0) == 0, "0.17.3 P1-1: getSlotLimit == 0");
        check(p11Bounded.insertItem(0, new ItemStack(Items.CARROT, 1), true).is(Items.CARROT),
            "0.17.3 P1-1: simulate=true insert rejected");
        check(p11Bounded.insertItem(0, new ItemStack(Items.CARROT, 1), false).is(Items.CARROT),
            "0.17.3 P1-1: simulate=false insert rejected");
        check(p11Bounded.extractItem(61, 1, true).isEmpty() && p11Bounded.extractItem(61, 1, false).isEmpty(),
            "0.17.3 P1-1: simulate & real extract blocked while locked");
        // Shift-click quick-move sweep across all 81 guarded slots -> 0 accepted
        int shiftAccepted = 0;
        for (int s = 0; s < 81; s++) {
            Slot sl = GreenhousePlantingManager.createGuardedPlantingSlot(p11Bounded, s, p11LimitSup, p11LockSup, p11ReadySup);
            if (sl.mayPlace(new ItemStack(Items.CARROT, 1))) shiftAccepted++;
        }
        check(shiftAccepted == 0, "0.17.3 P1-1: Shift-click quick-move blocked across all 81 slots");
        // Reopen UI -> fresh wrapper & slot still locked, safeInsert still preserves hand item
        IItemHandlerModifiable p11ReopenBounded = GreenhousePlantingManager.wrapPlantingItemHandler(
            p11LimitSup, p11LockSup, p11ReadySup, p11Transfer
        );
        Slot p11ReopenSlot0 = GreenhousePlantingManager.createGuardedPlantingSlot(
            p11ReopenBounded, 0, p11LimitSup, p11LockSup, p11ReadySup
        );
        ItemStack reopenAfter = p11ReopenSlot0.safeInsert(new ItemStack(Items.CARROT, 1), 1);
        check(reopenAfter.is(Items.CARROT) && reopenAfter.getCount() == 1 && p11Transfer.getStackInSlot(0).isEmpty()
            && p11Transfer.getStackInSlot(61).is(Items.WHEAT_SEEDS) && p11Custom.isEmpty(),
            "0.17.3 P1-1: UI reopen stays locked and preserves hand carrot, slot 61 wheat & empty NBT");

        // 2h. 0.17.3 P1-2 Strict WAL recovery checks (version, lock/WAL pairing, unexpected live slot item)
        // Capture a valid WAL snapshot from a genuine interrupted migration of slot 0 wheat_seeds
        AtomicInteger walCapOutage = new AtomicInteger(1);
        ItemStackHandler walCapStorage = new ItemStackHandler(81) {
            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                if (walCapOutage.get() <= 0) throw new RuntimeException("wal capture outage");
                walCapOutage.decrementAndGet();
                super.setStackInSlot(slot, stack);
            }
        };
        walCapStorage.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 1));
        CompoundTag baseWalTag = new CompoundTag();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(walCapStorage, baseWalTag) == MigrationResult.FAILED_CLOSED,
            "0.17.3 P1-2: captured genuine WAL snapshot");

        // Case (a): v0 + locked=true + WAL + unexpected slot 80 carrot -> FAILED_CLOSED, slot 80 & NBT intact!
        LargeItemStackTransfer walCaseA = new LargeItemStackTransfer(81, () -> 1, () -> false);
        walCaseA.setStackInSlot(80, new ItemStack(Items.CARROT, 1));
        CompoundTag walTagA = baseWalTag.copy();
        String walTagABefore = walTagA.toString();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(walCaseA, walTagA) == MigrationResult.FAILED_CLOSED,
            "0.17.3 P1-2a: v0 locked+WAL with unexpected slot 80 carrot fails closed");
        check(walCaseA.getStackInSlot(80).is(Items.CARROT) && walTagA.toString().equals(walTagABefore),
            "0.17.3 P1-2a: slot 80 carrot & NBT preserved untouched");

        // Case (b): v1 + missing lock + WAL + slot 80 carrot -> FAILED_CLOSED, slot 80 & NBT intact!
        LargeItemStackTransfer walCaseB = new LargeItemStackTransfer(81, () -> 1, () -> false);
        walCaseB.setStackInSlot(80, new ItemStack(Items.CARROT, 1));
        CompoundTag walTagB = baseWalTag.copy();
        walTagB.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).putInt(GreenhousePlantingManager.KEY_LAYOUT_VER, 1);
        walTagB.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).remove(GreenhousePlantingManager.KEY_MIGRATION_LOCKED);
        String walTagBBefore = walTagB.toString();
        check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(walCaseB, walTagB) == MigrationResult.FAILED_CLOSED,
            "0.17.3 P1-2b: v1 WAL without lock fails closed");
        check(walCaseB.getStackInSlot(80).is(Items.CARROT) && walTagB.toString().equals(walTagBBefore),
            "0.17.3 P1-2b: slot 80 carrot & NBT preserved untouched");

        // Case (c): v2 & v99 + locked + WAL + slot 80 carrot -> FAILED_CLOSED, slot 80 & NBT intact!
        for (int badVer : new int[]{2, 99}) {
            LargeItemStackTransfer walCaseC = new LargeItemStackTransfer(81, () -> 1, () -> false);
            walCaseC.setStackInSlot(80, new ItemStack(Items.CARROT, 1));
            CompoundTag walTagC = baseWalTag.copy();
            walTagC.getCompound(GreenhousePlantingManager.TAG_PLANTING_STATE).putInt(GreenhousePlantingManager.KEY_LAYOUT_VER, badVer);
            String walTagCBefore = walTagC.toString();
            check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(walCaseC, walTagC) == MigrationResult.FAILED_CLOSED,
                "0.17.3 P1-2c: layout_ver=" + badVer + " with WAL+lock fails closed");
            check(walCaseC.getStackInSlot(80).is(Items.CARROT) && walTagC.toString().equals(walTagCBefore),
                "0.17.3 P1-2c: layout_ver=" + badVer + " slot 80 carrot & NBT preserved untouched");
        }

        // Case (d): v0 & v1 + locked=true WITHOUT WAL -> FAILED_CLOSED (never unlocks and migrates as normal!)
        for (int lockOnlyVer : new int[]{0, 1}) {
            LargeItemStackTransfer walCaseD = new LargeItemStackTransfer(81, () -> 1, () -> false);
            walCaseD.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 1));
            CompoundTag walTagD = new CompoundTag();
            CompoundTag innerD = new CompoundTag();
            if (lockOnlyVer > 0) innerD.putInt(GreenhousePlantingManager.KEY_LAYOUT_VER, lockOnlyVer);
            innerD.putBoolean(GreenhousePlantingManager.KEY_MIGRATION_LOCKED, true);
            walTagD.put(GreenhousePlantingManager.TAG_PLANTING_STATE, innerD);
            String walTagDBefore = walTagD.toString();
            check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(walCaseD, walTagD) == MigrationResult.FAILED_CLOSED,
                "0.17.3 P1-2d: layout_ver=" + lockOnlyVer + " locked without WAL fails closed");
            check(walCaseD.getStackInSlot(0).is(Items.WHEAT_SEEDS) && walCaseD.getStackInSlot(1).isEmpty()
                && walTagD.toString().equals(walTagDBefore),
                "0.17.3 P1-2d: layout_ver=" + lockOnlyVer + " storage & NBT untouched");
        }

        // 2i. 0.17.3 P1-3 Real MBD2 ItemHandlerWrapper + LargeItemStackTransfer: side==null, Auto-Pull, Auto-Eject & Unformed
        LargeItemStackTransfer autoTransfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
        ItemHandlerWrapper autoInRaw = new ItemHandlerWrapper(autoTransfer, IO.IN, false);
        ItemHandlerWrapper autoOutRaw = new ItemHandlerWrapper(autoTransfer, IO.OUT, false);
        ItemHandlerWrapper nullSideRaw = new ItemHandlerWrapper(autoTransfer, IO.BOTH, false);
        CompoundTag autoTag = new CompoundTag();
        AtomicInteger autoTierLimit = new AtomicInteger(25);
        AtomicBoolean autoLocked = new AtomicBoolean(false);
        java.util.function.BooleanSupplier autoLockSup = () ->
            autoLocked.get() || GreenhousePlantingManager.isHatchMigrationLocked(autoTag);
        java.util.function.BooleanSupplier autoReadySup = () ->
            !autoLocked.get()
                && GreenhousePlantingManager.migrateHatchInventoryIfNeeded(autoTransfer, autoTag) != MigrationResult.FAILED_CLOSED
                && !GreenhousePlantingManager.isHatchMigrationLocked(autoTag);
        IItemHandlerModifiable nullSideGuarded = GreenhousePlantingManager.wrapPlantingItemHandler(
            autoTierLimit::get, autoLockSup, autoReadySup, nullSideRaw
        );
        check(GreenhousePlantingManager.isWrappedPlantingHandler(nullSideGuarded),
            "0.17.3 P1-3: side==null planting handler identified as wrapped");
        check(nullSideGuarded.insertItem(25, new ItemStack(Items.WHEAT_SEEDS, 1), true).is(Items.WHEAT_SEEDS)
            && nullSideGuarded.insertItem(25, new ItemStack(Items.WHEAT_SEEDS, 1), false).is(Items.WHEAT_SEEDS)
            && autoTransfer.getStackInSlot(25).isEmpty(),
            "0.17.3 P1-3: side==null capability rejects out-of-range slot 25 on H1");

        IItemHandlerModifiable guardedAutoIn = GreenhousePlantingManager.wrapPlantingItemHandler(
            autoTierLimit::get, autoLockSup, autoReadySup, autoInRaw
        );
        IItemHandlerModifiable guardedAutoOut = GreenhousePlantingManager.wrapPlantingItemHandler(
            autoTierLimit::get, autoLockSup, autoReadySup, autoOutRaw
        );

        // Unformed (limit=0) Auto-Pull MUST refuse pulling anything from neighbor chest
        ItemStackHandler neighborChest = new ItemStackHandler(9);
        neighborChest.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 26));
        java.util.List<ItemStack> autoDrops = new java.util.ArrayList<>();
        autoTierLimit.set(0);
        GreenhousePlantingManager.executePlantingAutoIO(
            guardedAutoIn, guardedAutoOut, autoTransfer, neighborChest, IO.IN, autoLockSup, autoTierLimit::get, autoDrops::add
        );
        check(neighborChest.getStackInSlot(0).getCount() == 26 && autoTransfer.getStackInSlot(0).isEmpty() && autoDrops.isEmpty(),
            "0.17.3 P1-3: unformed planting hatch refuses Auto-Pull");

        // H1 (limit=25) Auto-Pull from neighbor chest with 26 wheat_seeds -> pulls 25 into 0..24, leaves 1 in chest, slot 25 empty!
        autoTierLimit.set(25);
        GreenhousePlantingManager.executePlantingAutoIO(
            guardedAutoIn, guardedAutoOut, autoTransfer, neighborChest, IO.IN, autoLockSup, autoTierLimit::get, autoDrops::add
        );
        check(neighborChest.getStackInSlot(0).is(Items.WHEAT_SEEDS) && neighborChest.getStackInSlot(0).getCount() == 1 && autoDrops.isEmpty(),
            "0.17.3 P1-3: H1 Auto-Pull stops at 25/25 and leaves 26th wheat_seeds in neighbor chest");
        check(autoTransfer.getStackInSlot(24).is(Items.WHEAT_SEEDS) && autoTransfer.getStackInSlot(25).isEmpty(),
            "0.17.3 P1-3: H1 Auto-Pull fills 0..24 and leaves hidden slot 25 empty");

        // H2 (limit=49) Auto-Pull with 25 more seeds in chest -> pulls 24 into 25..48, leaves 1 in chest, slot 49 empty!
        neighborChest.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 25));
        autoTierLimit.set(49);
        GreenhousePlantingManager.executePlantingAutoIO(
            guardedAutoIn, guardedAutoOut, autoTransfer, neighborChest, IO.IN, autoLockSup, autoTierLimit::get, autoDrops::add
        );
        check(neighborChest.getStackInSlot(0).is(Items.WHEAT_SEEDS) && neighborChest.getStackInSlot(0).getCount() == 1 && autoDrops.isEmpty(),
            "0.17.3 P1-3: H2 Auto-Pull stops at 49/49 and leaves 50th wheat_seeds in neighbor chest");
        check(autoTransfer.getStackInSlot(48).is(Items.WHEAT_SEEDS) && autoTransfer.getStackInSlot(49).isEmpty(),
            "0.17.3 P1-3: H2 Auto-Pull fills 25..48 and leaves hidden slot 49 empty");

        // Locked (FAILED_CLOSED) Auto-Eject & Auto-Pull MUST both be 100% blocked!
        ItemStackHandler ejectTarget = new ItemStackHandler(9);
        autoLocked.set(true);
        GreenhousePlantingManager.executePlantingAutoIO(
            guardedAutoIn, guardedAutoOut, autoTransfer, ejectTarget, IO.BOTH, autoLockSup, autoTierLimit::get, autoDrops::add
        );
        check(ejectTarget.getStackInSlot(0).isEmpty() && autoTransfer.getStackInSlot(0).is(Items.WHEAT_SEEDS) && autoDrops.isEmpty(),
            "0.17.3 P1-3: FAILED_CLOSED lock completely blocks Auto-Eject and Auto-Pull");

        // 2j. 0.17.3 P1-4 Controller v2 first-read strict validation of cmnh_gh_tile_runs
        GreenhousePlantingManager.clearRuntimeState();
        GlobalPos ctrlPos = GlobalPos.of(Level.OVERWORLD, new BlockPos(100, 64, 200));

        // (a) cmnh_gh_layout_ver=2 + cmnh_gh_tile_runs=[5] -> FAILED_CLOSED, locked, NBT untouched
        CompoundTag v2BadElem = new CompoundTag();
        v2BadElem.putInt(GreenhousePlantingManager.KEY_CTRL_LAYOUT_VER, 2);
        ListTag badIntRuns = new ListTag();
        badIntRuns.add(IntTag.valueOf(5));
        v2BadElem.put(GreenhousePlantingManager.TAG_TILE_RUNS, badIntRuns);
        String v2BadElemBefore = v2BadElem.toString();
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(ctrlPos, v2BadElem) == MigrationResult.FAILED_CLOSED,
            "0.17.3 P1-4a: v2 controller with cmnh_gh_tile_runs=[5] fails closed");
        check(GreenhousePlantingManager.isControllerMigrationLocked(ctrlPos) && v2BadElem.toString().equals(v2BadElemBefore),
            "0.17.3 P1-4a: v2 bad-element controller locked & NBT untouched");

        // (b) cmnh_gh_layout_ver=2 + out-of-range slot 81 -> FAILED_CLOSED, locked, NBT untouched
        CompoundTag v2BadSlot = new CompoundTag();
        v2BadSlot.putInt(GreenhousePlantingManager.KEY_CTRL_LAYOUT_VER, 2);
        ListTag oobRuns = new ListTag();
        CompoundTag oobEntry = new CompoundTag();
        oobEntry.putInt("s", 81); oobEntry.putString("id", "minecraft:wheat_seeds"); oobEntry.putInt("p", 10); oobEntry.putBoolean("w", false);
        oobRuns.add(oobEntry);
        v2BadSlot.put(GreenhousePlantingManager.TAG_TILE_RUNS, oobRuns);
        String v2BadSlotBefore = v2BadSlot.toString();
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(ctrlPos, v2BadSlot) == MigrationResult.FAILED_CLOSED,
            "0.17.3 P1-4b: v2 controller with out-of-range slot 81 fails closed");
        check(GreenhousePlantingManager.isControllerMigrationLocked(ctrlPos) && v2BadSlot.toString().equals(v2BadSlotBefore),
            "0.17.3 P1-4b: v2 oob-slot controller locked & NBT untouched");

        // (c) cmnh_gh_layout_ver=2 + duplicate slot 5 -> FAILED_CLOSED, locked, NBT untouched
        CompoundTag v2DupSlot = new CompoundTag();
        v2DupSlot.putInt(GreenhousePlantingManager.KEY_CTRL_LAYOUT_VER, 2);
        ListTag dupRuns = new ListTag();
        CompoundTag d1 = new CompoundTag();
        d1.putInt("s", 5); d1.putString("id", "minecraft:wheat_seeds"); d1.putInt("p", 10); d1.putBoolean("w", false);
        CompoundTag d2 = new CompoundTag();
        d2.putInt("s", 5); d2.putString("id", "minecraft:carrot"); d2.putInt("p", 20); d2.putBoolean("w", false);
        dupRuns.add(d1); dupRuns.add(d2);
        v2DupSlot.put(GreenhousePlantingManager.TAG_TILE_RUNS, dupRuns);
        String v2DupSlotBefore = v2DupSlot.toString();
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(ctrlPos, v2DupSlot) == MigrationResult.FAILED_CLOSED,
            "0.17.3 P1-4c: v2 controller with duplicate slot 5 fails closed");
        check(GreenhousePlantingManager.isControllerMigrationLocked(ctrlPos) && v2DupSlot.toString().equals(v2DupSlotBefore),
            "0.17.3 P1-4c: v2 duplicate-slot controller locked & NBT untouched");

        // (d) Valid v2 controller passes and clears runtime lock
        CompoundTag v2Good = new CompoundTag();
        v2Good.putInt(GreenhousePlantingManager.KEY_CTRL_LAYOUT_VER, 2);
        ListTag goodRuns = new ListTag();
        CompoundTag g1 = new CompoundTag();
        g1.putInt("s", 0); g1.putString("id", "minecraft:wheat_seeds"); g1.putInt("p", 12); g1.putBoolean("w", false);
        CompoundTag g2 = new CompoundTag();
        g2.putInt("s", 80); g2.putString("id", "minecraft:carrot"); g2.putInt("p", 3); g2.putBoolean("w", true);
        goodRuns.add(g1); goodRuns.add(g2);
        v2Good.put(GreenhousePlantingManager.TAG_TILE_RUNS, goodRuns);
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(ctrlPos, v2Good) == MigrationResult.ALREADY_CURRENT
            && !GreenhousePlantingManager.isControllerMigrationLocked(ctrlPos),
            "0.17.3 P1-4d: valid v2 controller passes and unlocks");
        GreenhousePlantingManager.clearRuntimeState();

        // 2k. 0.17.4 P2-1 Distinct unformed vs FAILED_CLOSED locked banner & non-duplicate gray hint text
        check("§7未接入成型的星穹温室".equals(GreenhousePlantingManager.formatPlantingBanner(false)),
            "0.17.4 P2-1: unformed banner text matches");
        check("§c种植仓迁移数据异常，已只读锁定并停止运行".equals(GreenhousePlantingManager.formatPlantingBanner(true)),
            "0.17.4 P2-1: locked banner text distinct from unformed");
        check("§7修复异常存档数据后将自动恢复操作".equals(GreenhousePlantingManager.formatPlantingHint(true, 3, true)),
            "0.17.4 P2-1: locked hint text uses concise gray guidance");
        check(!GreenhousePlantingManager.formatPlantingBanner(true).equals(GreenhousePlantingManager.formatPlantingHint(true, 3, true)),
            "0.17.4 P2-1: locked banner and hint no longer duplicate identical red text");

        // 2l. 0.17.4 P1 executePlantingAutoIO strict item & component conservation on both Eject & Pull
        // (1) Eject: neighbor accepts on simulate=true, rejects on simulate=false -> restores exact named item to slot 0!
        LargeItemStackTransfer ej1Transfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
        ItemStack ej1Seed = new ItemStack(Items.WHEAT_SEEDS, 1);
        ej1Seed.set(DataComponents.CUSTOM_NAME, Component.literal("eject_restore_seed"));
        ej1Transfer.setStackInSlot(0, ej1Seed.copy());
        ItemHandlerWrapper ej1Out = new ItemHandlerWrapper(ej1Transfer, IO.OUT, false);
        IItemHandlerModifiable ej1GuardedOut = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 25, () -> false, () -> true, ej1Out
        );
        ItemStackHandler rejectOnRealNeighbor = new ItemStackHandler(4) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (simulate) return super.insertItem(slot, stack, true);
                return stack; // rejects on real insert!
            }
        };
        java.util.List<ItemStack> ej1Drops = new java.util.ArrayList<>();
        GreenhousePlantingManager.executePlantingAutoIO(
            null, ej1GuardedOut, ej1Transfer, rejectOnRealNeighbor, IO.OUT, () -> false, () -> 25, ej1Drops::add
        );
        check(ej1Transfer.getStackInSlot(0).is(Items.WHEAT_SEEDS)
            && ej1Transfer.getStackInSlot(0).getCount() == 1
            && "eject_restore_seed".equals(ej1Transfer.getStackInSlot(0).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.4 P1-1: eject sim-accept/real-reject restores named seed to original slot 0");
        check(rejectOnRealNeighbor.getStackInSlot(0).isEmpty() && ej1Drops.isEmpty(),
            "0.17.4 P1-1: zero duplication & zero unnecessary drops on clean origin restore");

        // (2) Eject partial accept: stack of 4 named seeds, neighbor simulates accepting 4, actually accepts 1 & returns 3 ->
        //     neighbor holds 1, slot 0 restores 3 (total strictly 4 with intact components, 0 drops)!
        LargeItemStackTransfer ej2Transfer = new LargeItemStackTransfer(81, () -> 4, () -> false);
        ItemStack ej2Seed = new ItemStack(Items.CARROT, 4);
        ej2Seed.set(DataComponents.CUSTOM_NAME, Component.literal("eject_partial_seed"));
        ej2Transfer.setStackInSlot(0, ej2Seed.copy());
        ItemHandlerWrapper ej2Out = new ItemHandlerWrapper(ej2Transfer, IO.OUT, false);
        IItemHandlerModifiable ej2GuardedOut = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 25, () -> false, () -> true, ej2Out
        );
        ItemStackHandler partialAcceptNeighbor = new ItemStackHandler(4) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (simulate) return super.insertItem(slot, stack, true);
                if (slot == 0 && getStackInSlot(0).isEmpty() && !stack.isEmpty()) {
                    super.insertItem(0, stack.copyWithCount(1), false);
                    return stack.getCount() > 1 ? stack.copyWithCount(stack.getCount() - 1) : ItemStack.EMPTY;
                }
                return stack;
            }
        };
        java.util.List<ItemStack> ej2Drops = new java.util.ArrayList<>();
        GreenhousePlantingManager.executePlantingAutoIO(
            null, ej2GuardedOut, ej2Transfer, partialAcceptNeighbor, IO.OUT, () -> false, () -> 25, ej2Drops::add
        );
        check(partialAcceptNeighbor.getStackInSlot(0).is(Items.CARROT)
            && partialAcceptNeighbor.getStackInSlot(0).getCount() == 1
            && "eject_partial_seed".equals(partialAcceptNeighbor.getStackInSlot(0).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.4 P1-2: partial neighbor holds exact 1 named carrot");
        check(ej2Transfer.getStackInSlot(0).is(Items.CARROT)
            && ej2Transfer.getStackInSlot(0).getCount() == 3
            && "eject_partial_seed".equals(ej2Transfer.getStackInSlot(0).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.4 P1-2: origin slot 0 restores exact 3 named carrots (total 1+3=4 conserved)");
        check(ej2Drops.isEmpty(), "0.17.4 P1-2: zero unnecessary drops on partial origin restore");

        // (3) Eject rejected AND origin slot 0 was occupied by a NEW item during callback ->
        //     NEVER overwrites new item, NEVER writes hidden slots, hands exact ejected seed to fallbackDropper!
        LargeItemStackTransfer ej3Transfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
        ItemStack ej3Orig = new ItemStack(Items.WHEAT_SEEDS, 1);
        ej3Orig.set(DataComponents.CUSTOM_NAME, Component.literal("ejected_wheat"));
        ej3Transfer.setStackInSlot(0, ej3Orig.copy());
        ItemHandlerWrapper ej3Out = new ItemHandlerWrapper(ej3Transfer, IO.OUT, false);
        IItemHandlerModifiable ej3GuardedOut = GreenhousePlantingManager.wrapPlantingItemHandler(
            () -> 25, () -> false, () -> true, ej3Out
        );
        ItemStackHandler hijackOriginNeighbor = new ItemStackHandler(4) {
            boolean hijacked = false;
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (simulate) return super.insertItem(slot, stack, true);
                if (!hijacked) {
                    hijacked = true;
                    ItemStack newcomer = new ItemStack(Items.POTATO, 1);
                    newcomer.set(DataComponents.CUSTOM_NAME, Component.literal("new_occupant"));
                    ej3Transfer.setStackInSlot(0, newcomer);
                }
                return stack;
            }
        };
        java.util.List<ItemStack> ej3Drops = new java.util.ArrayList<>();
        GreenhousePlantingManager.executePlantingAutoIO(
            null, ej3GuardedOut, ej3Transfer, hijackOriginNeighbor, IO.OUT, () -> false, () -> 25, ej3Drops::add
        );
        check(ej3Transfer.getStackInSlot(0).is(Items.POTATO)
            && "new_occupant".equals(ej3Transfer.getStackInSlot(0).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.4 P1-3: new occupant in slot 0 is NEVER overwritten");
        int ej3OtherSlots = 0;
        for (int i = 1; i < 81; i++) {
            if (!ej3Transfer.getStackInSlot(i).isEmpty()) ej3OtherSlots++;
        }
        check(ej3OtherSlots == 0, "0.17.4 P1-3: no hidden or other slots written");
        check(ej3Drops.size() == 1 && ej3Drops.get(0).is(Items.WHEAT_SEEDS)
            && ej3Drops.get(0).getCount() == 1
            && "ejected_wheat".equals(ej3Drops.get(0).get(DataComponents.CUSTOM_NAME).getString()),
            "0.17.4 P1-3: displaced ejected wheat handed intact to fallbackDropper");

        // (4) Pull from extract-only neighbor whose extractItem callback drops tier limit to 0 (and subcase 4b sets lock=true) ->
        //     guardedSelfIn rejects, no hidden slot written, lock NOT bypassed, extract-only neighbor refuses return ->
        //     exact item handed to fallbackDropper (strict 1==1 conservation)!
        for (boolean flipLockInsteadOfZeroLimit : new boolean[]{false, true}) {
            LargeItemStackTransfer pullTransfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
            ItemHandlerWrapper pullIn = new ItemHandlerWrapper(pullTransfer, IO.IN, false);
            AtomicInteger dynLimit = new AtomicInteger(25);
            AtomicBoolean dynLock = new AtomicBoolean(false);
            IItemHandlerModifiable pullGuardedIn = GreenhousePlantingManager.wrapPlantingItemHandler(
                dynLimit::get, dynLock::get, () -> !dynLock.get(), pullIn
            );
            ItemStackHandler extractOnlyNeighbor = new ItemStackHandler(4) {
                @Override
                public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    return stack; // strictly extract-only neighbor!
                }
                @Override
                public ItemStack extractItem(int slot, int amount, boolean simulate) {
                    ItemStack out = super.extractItem(slot, amount, simulate);
                    if (!simulate && !out.isEmpty()) {
                        if (flipLockInsteadOfZeroLimit) {
                            dynLock.set(true);
                        } else {
                            dynLimit.set(0);
                        }
                    }
                    return out;
                }
            };
            ItemStack pulledSeed = new ItemStack(Items.BEETROOT_SEEDS, 1);
            pulledSeed.set(DataComponents.CUSTOM_NAME, Component.literal("pulled_conserved_seed"));
            extractOnlyNeighbor.setStackInSlot(0, pulledSeed.copy());
            java.util.List<ItemStack> pullDrops = new java.util.ArrayList<>();
            GreenhousePlantingManager.executePlantingAutoIO(
                pullGuardedIn, null, pullTransfer, extractOnlyNeighbor, IO.IN, dynLock::get, dynLimit::get, pullDrops::add
            );
            int inHatch = 0;
            for (int i = 0; i < 81; i++) {
                if (!pullTransfer.getStackInSlot(i).isEmpty()) inHatch++;
            }
            check(inHatch == 0 && extractOnlyNeighbor.getStackInSlot(0).isEmpty(),
                "0.17.4 P1-4(lock=" + flipLockInsteadOfZeroLimit + "): zero items written into hatch or hidden slots");
            check(pullDrops.size() == 1 && pullDrops.get(0).is(Items.BEETROOT_SEEDS)
                && pullDrops.get(0).getCount() == 1
                && "pulled_conserved_seed".equals(pullDrops.get(0).get(DataComponents.CUSTOM_NAME).getString()),
                "0.17.4 P1-4(lock=" + flipLockInsteadOfZeroLimit + "): extract-only mid-pull destabilization drops exact intact seed");
        }

        // 2m. 0.17.4 P2-1 Same-window lock -> recovery live sync (SAME Slot instance, NEVER rebuilt!)
        LargeItemStackTransfer sameWinTransfer = new LargeItemStackTransfer(81, () -> 1, () -> false);
        sameWinTransfer.setStackInSlot(61, new ItemStack(Items.WHEAT_SEEDS, 1));
        CompoundTag sameWinTag = new CompoundTag();
        AtomicBoolean sameWinRuntimeLock = new AtomicBoolean(false);
        java.util.function.BooleanSupplier sameWinLockSup = () ->
            GreenhousePlantingManager.isHatchMigrationLocked(sameWinTag) || sameWinRuntimeLock.get();
        java.util.function.BooleanSupplier sameWinReadySup = () -> {
            MigrationResult r = GreenhousePlantingManager.migrateHatchInventoryIfNeeded(sameWinTransfer, sameWinTag);
            if (r == MigrationResult.FAILED_CLOSED) {
                sameWinRuntimeLock.set(true);
                return false;
            }
            sameWinRuntimeLock.set(false);
            return !GreenhousePlantingManager.isHatchMigrationLocked(sameWinTag);
        };
        java.util.function.IntSupplier sameWinLimitSup = () -> sameWinLockSup.getAsBoolean() ? 0 : 81;
        IItemHandlerModifiable sameWinBounded = GreenhousePlantingManager.wrapPlantingItemHandler(
            sameWinLimitSup, sameWinLockSup, sameWinReadySup, sameWinTransfer
        );
        Slot sameWinSlot0 = GreenhousePlantingManager.createGuardedPlantingSlot(
            sameWinBounded, 0, sameWinLimitSup, sameWinLockSup, sameWinReadySup
        );
        // Step 1: While locked -> sameWinSlot0 rejects placement & safeInsert leaves carrot untouched
        check(!sameWinSlot0.mayPlace(new ItemStack(Items.CARROT, 1)),
            "0.17.4 P2-1 same-window: initially locked slot0.mayPlace == false");
        ItemStack lockedTry = sameWinSlot0.safeInsert(new ItemStack(Items.CARROT, 1), 1);
        check(lockedTry.is(Items.CARROT) && lockedTry.getCount() == 1 && sameWinTransfer.getStackInSlot(0).isEmpty(),
            "0.17.4 P2-1 same-window: initially locked safeInsert preserves hand carrot");
        // Step 2: Fix abnormal slot 61 & unlock WITHOUT recreating sameWinSlot0 or sameWinBounded!
        sameWinTransfer.setStackInSlot(61, ItemStack.EMPTY);
        sameWinRuntimeLock.set(false);
        check(sameWinSlot0.mayPlace(new ItemStack(Items.CARROT, 1)),
            "0.17.4 P2-1 same-window: after recovery SAME slot0.mayPlace immediately becomes true");
        ItemStack recoveredTry = sameWinSlot0.safeInsert(new ItemStack(Items.CARROT, 1), 1);
        check(recoveredTry.isEmpty() && sameWinTransfer.getStackInSlot(0).is(Items.CARROT),
            "0.17.4 P2-1 same-window: after recovery SAME slot0.safeInsert places carrot cleanly");
        check(sameWinSlot0.mayPickup(null), "0.17.4 P2-1 same-window: after recovery SAME slot0.mayPickup == true");
        ItemStack pickedUp = sameWinSlot0.remove(1);
        check(pickedUp.is(Items.CARROT) && pickedUp.getCount() == 1 && sameWinTransfer.getStackInSlot(0).isEmpty(),
            "0.17.4 P2-1 same-window: after recovery SAME slot0.remove extracts carrot cleanly");

        // 2n. 0.17.4 P2-2 Failure log deduplication per (GlobalPos, reason)
        GreenhousePlantingManager.clearRuntimeState();
        GlobalPos dedupCtrlPos = GlobalPos.of(Level.OVERWORLD, new BlockPos(321, 70, -123));
        long logBase = GreenhousePlantingManager.getEmittedFailureLogCount();
        for (int rep = 0; rep < 20; rep++) {
            check(GreenhousePlantingManager.validateAndTrackControllerMigration(dedupCtrlPos, v2BadElem.copy()) == MigrationResult.FAILED_CLOSED,
                "0.17.4 P2-2 dedup ctrl rep #" + rep + " still fails closed");
        }
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - logBase == 1L,
            "0.17.4 P2-2: 20 consecutive identical controller failures emit exact 1 ERROR log");
        // Reason changes at same GlobalPos -> emits +1, subsequent 10 identical calls emit +0
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(dedupCtrlPos, v2BadSlot.copy()) == MigrationResult.FAILED_CLOSED,
            "0.17.4 P2-2: changed failure reason still fails closed");
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - logBase == 2L,
            "0.17.4 P2-2: changed failure reason emits exact +1 ERROR log");
        for (int rep = 0; rep < 10; rep++) {
            GreenhousePlantingManager.validateAndTrackControllerMigration(dedupCtrlPos, v2BadSlot.copy());
        }
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - logBase == 2L,
            "0.17.4 P2-2: repeated changed reason emits 0 extra logs");
        // Recover -> then fail again with original reason -> emits exact +1
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(dedupCtrlPos, v2Good.copy()) == MigrationResult.ALREADY_CURRENT,
            "0.17.4 P2-2: valid controller clears failure log dedup state");
        check(GreenhousePlantingManager.validateAndTrackControllerMigration(dedupCtrlPos, v2BadElem.copy()) == MigrationResult.FAILED_CLOSED,
            "0.17.4 P2-2: post-recovery failure fails closed");
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - logBase == 3L,
            "0.17.4 P2-2: post-recovery recurrence emits exact +1 ERROR log");

        // Hatch migration failure log deduplication (20x -> reason change -> recover -> re-fail)
        GlobalPos dedupHatchPos = GlobalPos.of(Level.OVERWORLD, new BlockPos(322, 70, -123));
        LargeItemStackTransfer dedupHatch = new LargeItemStackTransfer(81, () -> 1, () -> false);
        dedupHatch.setStackInSlot(61, new ItemStack(Items.WHEAT_SEEDS, 1));
        long hatchLogBase = GreenhousePlantingManager.getEmittedFailureLogCount();
        for (int rep = 0; rep < 20; rep++) {
            check(GreenhousePlantingManager.migrateHatchInventoryIfNeeded(
                dedupHatch, new CompoundTag(), null, null,
                r -> GreenhousePlantingManager.logMigrationFailureOnce(dedupHatchPos, r)
            ) == MigrationResult.FAILED_CLOSED, "0.17.4 P2-2 dedup hatch rep #" + rep);
        }
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - hatchLogBase == 1L,
            "0.17.4 P2-2: 20 consecutive identical hatch failures emit exact 1 ERROR log");
        dedupHatch.setStackInSlot(61, ItemStack.EMPTY);
        dedupHatch.setStackInSlot(80, new ItemStack(Items.CARROT, 1));
        GreenhousePlantingManager.migrateHatchInventoryIfNeeded(
            dedupHatch, new CompoundTag(), null, null,
            r -> GreenhousePlantingManager.logMigrationFailureOnce(dedupHatchPos, r)
        );
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - hatchLogBase == 2L,
            "0.17.4 P2-2: hatch reason change (slot 61 -> slot 80) emits +1 ERROR log");
        GreenhousePlantingManager.clearMigrationFailureLog(dedupHatchPos);
        GreenhousePlantingManager.migrateHatchInventoryIfNeeded(
            dedupHatch, new CompoundTag(), null, null,
            r -> GreenhousePlantingManager.logMigrationFailureOnce(dedupHatchPos, r)
        );
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - hatchLogBase == 3L,
            "0.17.4 P2-2: hatch re-failure after recovery emits +1 ERROR log");

        // 0.17.5 P2-1 Alternating-reason dedup within same fault episode (4 retries x 2 reasons = exact 2 ERRORs, NOT 8!)
        GlobalPos altPos = GlobalPos.of(Level.OVERWORLD, new BlockPos(323, 70, -123));
        long altBase = GreenhousePlantingManager.getEmittedFailureLogCount();
        for (int retry = 0; retry < 4; retry++) {
            GreenhousePlantingManager.logMigrationFailureOnce(altPos, "Greenhouse planting hatch slot write/verify exception: outage");
            GreenhousePlantingManager.logMigrationFailureOnce(altPos, "Greenhouse planting hatch migration write/verify failed; attempting verified rollback");
        }
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - altBase == 2L,
            "0.17.5 P2-1: 4 retries alternating 2 distinct reasons emit exact 2 unique ERROR logs (not 8)");
        GreenhousePlantingManager.clearMigrationFailureLog(altPos);
        GreenhousePlantingManager.logMigrationFailureOnce(altPos, "Greenhouse planting hatch slot write/verify exception: outage");
        check(GreenhousePlantingManager.getEmittedFailureLogCount() - altBase == 3L,
            "0.17.5 P2-1: after recovery, recurrence logs again cleanly");
        GreenhousePlantingManager.clearRuntimeState();

        // Controller valid migration & idempotency
        CompoundTag ctrlTag = new CompoundTag();
        ListTag runs = new ListTag();
        CompoundTag r0 = new CompoundTag();
        r0.putInt("s", 10); r0.putString("id", "minecraft:wheat_seeds"); r0.putInt("p", 420); r0.putBoolean("w", true);
        runs.add(r0);
        ctrlTag.put(GreenhousePlantingManager.TAG_TILE_RUNS, runs);
        check(GreenhousePlantingManager.migrateControllerRunsIfNeeded(ctrlTag) == MigrationResult.MIGRATED,
            "valid controller runs migrate");
        check(ctrlTag.getList(GreenhousePlantingManager.TAG_TILE_RUNS, 10).getCompound(0).getInt("s") == 12,
            "controller slot 10 -> 12");
        check(GreenhousePlantingManager.migrateControllerRunsIfNeeded(ctrlTag) == MigrationResult.ALREADY_CURRENT,
            "controller migration idempotent");
    }

    // ── Suite 3: MultiblockEffectsSpec Frozen JSON, P1-4 Alignment & Euler XYZ ──

    private static void runSuite3MultiblockEffectsSpec() {
        MultiblockEffectsSpec spec = MultiblockEffectsSpec.getEmbedded();
        check("cmnh.fx/10.4".equals(spec.schema()), "FX schema is cmnh.fx/10.4");
        check(EXPECTED_FX_SHA256.equals(spec.sha256()), "FX embedded resource SHA-256 matches frozen baseline");
        check(spec.allByCode().size() == 16, "all 16 machines parsed");
        check(spec.animatedByController().size() == 11, "exact 11 animated controllers");

        for (String nativeId : List.of(
            "cmnh:starfire_primitive_kiln",
            "cmnh:glimmer_nursery",
            "cmnh:starlight_greenhouse",
            "cmnh:medium_starlight_greenhouse",
            "cmnh:large_starlight_greenhouse"
        )) {
            check(!spec.isAnimatedController(ResourceLocation.parse(nativeId)),
                "native controller excluded from FX renderer: " + nativeId);
        }

        int totalCubes = 0, totalRings = 0, totalBeams = 0, totalParts = 0;
        int idleVisibleParts = 0, idleHiddenParts = 0, blockBoundParts = 0;
        Set<String> machinesWithIdleVisibleParts = new HashSet<>();
        for (MachineEffectSpec m : spec.animatedByController().values()) {
            totalCubes += m.rotatingCubes().size();
            totalRings += m.rings().size();
            totalBeams += m.beams().size();
            totalParts += m.movingParts().size();
            for (MovingPartSpec mp : m.movingParts()) {
                if (mp.visibleAtIdle()) {
                    idleVisibleParts++;
                    machinesWithIdleVisibleParts.add(m.code());
                    checkApprox(mp.idlePhase(), 0.0, 1e-9, m.code() + ":" + mp.name() + " idlePhase == 0");
                } else {
                    idleHiddenParts++;
                    check(MultiblockEffectsSpec.isHiddenAtIdle(mp.curve()),
                        "only energy curves hidden at idle: " + mp.curve());
                }
                if (!mp.surfaceIsHex()) {
                    blockBoundParts++;
                    check(mp.surface().contains(":"), "block surface is RL: " + mp.surface());
                }
            }
        }
        check(totalCubes == 16, "total rotatingCubes == 16");
        check(totalRings == 8, "total rings == 8");
        check(totalBeams == 20, "total beams == 20");
        check(totalParts == 25, "total movingParts == 25");
        check(idleVisibleParts == 14 && machinesWithIdleVisibleParts.size() == 5,
            "P1-4: 5 machines have exact 14 movingParts visible at idle (got " + idleVisibleParts + " across " + machinesWithIdleVisibleParts + ")");
        check(idleHiddenParts == 11, "P1-4: exact 11 energy movingParts hidden at idle");
        check(blockBoundParts == 13, "P1-4: exact 13 movingParts bound to real block textures (got " + blockBoundParts + ")");

        // P1-4 Exact X -> Y -> Z Euler rotation order numerical verification
        Vector3f sample = new Vector3f(1.3f, -2.1f, 0.7f);
        Vector3f refXYZ = MultiblockEffectsSpec.rotateEulerXYZ(sample, 23.0, 41.0, 67.0);
        Matrix4f matXYZ = MultiblockEffectsSpec.eulerXYZMatrix(23f, 41f, 67f);
        Vector3f gotMat = matXYZ.transformPosition(new Vector3f(sample));
        checkApprox(gotMat.x, refXYZ.x, 1e-5, "P1-4 eulerXYZMatrix X matches X->Y->Z");
        checkApprox(gotMat.y, refXYZ.y, 1e-5, "P1-4 eulerXYZMatrix Y matches X->Y->Z");
        checkApprox(gotMat.z, refXYZ.z, 1e-5, "P1-4 eulerXYZMatrix Z matches X->Y->Z");

        // Verify PoseStack Z -> Y -> X mulPose right-multiplication produces identical X->Y->Z vector
        PoseStack ps = new PoseStack();
        ps.mulPose(Axis.ZP.rotationDegrees(67f));
        ps.mulPose(Axis.YP.rotationDegrees(41f));
        ps.mulPose(Axis.XP.rotationDegrees(23f));
        Vector3f gotPose = ps.last().pose().transformPosition(new Vector3f(sample));
        checkApprox(gotPose.x, refXYZ.x, 1e-5, "P1-4 PoseStack(Z->Y->X) X matches X->Y->Z");
        checkApprox(gotPose.y, refXYZ.y, 1e-5, "P1-4 PoseStack(Z->Y->X) Y matches X->Y->Z");
        checkApprox(gotPose.z, refXYZ.z, 1e-5, "P1-4 PoseStack(Z->Y->X) Z matches X->Y->Z");

        // Prove wrong order (X -> Y -> Z mulPose) would NOT match
        PoseStack wrongPs = new PoseStack();
        wrongPs.mulPose(Axis.XP.rotationDegrees(23f));
        wrongPs.mulPose(Axis.YP.rotationDegrees(41f));
        wrongPs.mulPose(Axis.ZP.rotationDegrees(67f));
        Vector3f wrongVec = wrongPs.last().pose().transformPosition(new Vector3f(sample));
        check(wrongVec.distance(refXYZ) > 0.5f, "P1-4 wrong mulPose order cleanly distinguished");

        // 4-facing basis, AABB containment, LOD & state machine
        BlockPos origin = new BlockPos(10, 64, -20);
        for (MachineEffectSpec m : spec.animatedByController().values()) {
            for (Direction front : new Direction[]{Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST}) {
                AABB box = MultiblockEffectsSpec.computeWorldRenderBounds(origin, front, m);
                Vec3 center = MultiblockEffectsSpec.localToWorld(origin, front, m.offsetX(), m.offsetY(), m.offsetZ());
                check(box.contains(center), m.code() + " " + front + " AABB contains offset");
                for (BeamSpec b : m.beams()) {
                    check(box.contains(MultiblockEffectsSpec.localToWorld(origin, front, b.startX(), b.startY(), b.startZ())), "beam start in AABB");
                    check(box.contains(MultiblockEffectsSpec.localToWorld(origin, front, b.endX(), b.endY(), b.endZ())), "beam end in AABB");
                }
                for (MovingPartSpec mp : m.movingParts()) {
                    check(box.contains(MultiblockEffectsSpec.localToWorld(origin, front, mp.sweepMinX(), mp.sweepMinY(), mp.sweepMinZ())), "sweep min in AABB");
                    check(box.contains(MultiblockEffectsSpec.localToWorld(origin, front, mp.sweepMaxX(), mp.sweepMaxY(), mp.sweepMaxZ())), "sweep max in AABB");
                }
            }
        }
        LodTier t0 = spec.selectLod(40.0);
        LodTier t1 = spec.selectLod(80.0);
        LodTier t2 = spec.selectLod(128.0);
        check(t0 != null && t0.segments() == 48 && t0.particles() == 1.0, "LOD 40");
        check(t1 != null && t1.segments() == 24 && t1.particles() == 0.25, "LOD 80");
        check(t2 != null && t2.segments() == 12 && t2.particles() == 0.0, "LOD 128");
        check(spec.selectLod(128.1) == null, "LOD >128 culled");
        check(spec.resolveVisualState(false, true, "working") == VisualState.OFF, "unloaded -> OFF");
        check(spec.resolveVisualState(true, false, "working") == VisualState.OFF, "unformed -> OFF");
        check(spec.resolveVisualState(true, true, "formed") == VisualState.IDLE, "formed -> IDLE");
        check(spec.resolveVisualState(true, true, "working") == VisualState.WORKING, "working -> WORKING");
    }

    // ── Suite 4: AdaptiveHatchRenderer 16-Controller Shell Camouflage Mapping ──

    private static void runSuite4AdaptiveHatchShellMapping() {
        Map<String, String> expectedShells = Map.ofEntries(
            Map.entry("cmnh:deep_space_listening_station", "create:industrial_iron_block"),
            Map.entry("cmnh:moon_rabbit_pounding_table", "ad_astra:moon_stone_bricks"),
            Map.entry("cmnh:solar_sail_weaving_mill", "create:industrial_iron_block"),
            Map.entry("cmnh:starfire_stellar_furnace", "create:industrial_iron_block"),
            Map.entry("cmnh:relic_appraisal_table", "botania:polished_livingrock"),
            Map.entry("cmnh:peach_prefab_workshop", "create:polished_cut_andesite"),
            Map.entry("cmnh:heavy_oil_press", "create:industrial_iron_block"),
            Map.entry("cmnh:bookwyrm_print_house", "malum:runewood_boards"),
            Map.entry("cmnh:spirit_casting_altar", "malum:twisted_rock_tiles"),
            Map.entry("cmnh:magnetic_precision_works", "create:industrial_iron_block"),
            Map.entry("cmnh:astral_mana_tower", "botania:livingrock_bricks"),
            Map.entry("cmnh:starfire_primitive_kiln", "create:cut_granite_bricks"),
            Map.entry("cmnh:glimmer_nursery", "minecraft:oak_planks"),
            Map.entry("cmnh:starlight_greenhouse", "create:polished_cut_andesite"),
            Map.entry("cmnh:medium_starlight_greenhouse", "create:industrial_iron_block"),
            Map.entry("cmnh:large_starlight_greenhouse", "create:polished_cut_calcite")
        );
        for (Map.Entry<String, String> e : expectedShells.entrySet()) {
            ResourceLocation got = AdaptiveHatchRenderer.resolveShellBlockIdForController(ResourceLocation.parse(e.getKey()));
            check(got != null && e.getValue().equals(got.toString()), "shell mapping for " + e.getKey());
        }
        check(AdaptiveHatchRenderer.resolveShellBlockIdForController(ResourceLocation.parse("cmnh:starlight_infusion_altar")) == null,
            "infusion altar keeps dedicated mosaic resolver");
    }

    // ── Suite 5: Mbd2ShapeInfoBridge Strict Registry & Zero-Hatch Preview ──

    private static void runSuite5Mbd2BridgeStrictPreview() {
        boolean threwMissing = false;
        try {
            Mbd2ShapeInfoBridge.requireBlock("cmnh:definitely_missing_block_xyz");
        } catch (IllegalStateException expected) {
            threwMissing = true;
        }
        check(threwMissing, "requireBlock throws on missing block (no iron_block fallback)");
        check(Mbd2ShapeInfoBridge.requireBlock("minecraft:stone") == Blocks.STONE, "requireBlock resolves valid block");

        TraceabilityPredicate pad = Mbd2ShapeInfoBridge.padPredicate(
            "minecraft:stone",
            new String[]{"minecraft:oak_planks", "minecraft:cobblestone"},
            new String[]{"#minecraft:logs"},
            "minecraft:chest",
            1
        );
        BlockPattern pattern = FactoryBlockPattern.start()
            .aisle("PCP")
            .where('C', Predicates.controller(Mbd2ShapeInfoBridge.strictBlock("minecraft:furnace")))
            .where('P', pad)
            .build();
        BlockInfo[][][] preview = pattern.getPreview(new int[]{1});
        int stoneCount = 0, furnaceCount = 0;
        for (BlockInfo[][] plane : preview) {
            for (BlockInfo[] row : plane) {
                for (BlockInfo cell : row) {
                    if (cell == null) continue;
                    var bs = cell.getBlockState();
                    check(!bs.is(Blocks.CHEST), "preview never places limited hatch block");
                    check(!bs.is(Blocks.OAK_PLANKS), "preview never places non-shell variant");
                    check(!bs.is(Blocks.IRON_BLOCK), "preview never falls back to iron_block");
                    if (bs.is(Blocks.STONE)) stoneCount++;
                    if (bs.is(Blocks.FURNACE)) furnaceCount++;
                }
            }
        }
        check(stoneCount == 2 && furnaceCount == 1, "preview contains exact 2 shell pads + 1 controller");
    }

    // ── Suite 6: P0-1 Real MultiBufferSource.BufferSource Vertex Submission & PoseStack Safety ──

    /**
     * Real {@link MultiBufferSource.BufferSource} subclass that executes real Mojang
     * {@link com.mojang.blaze3d.vertex.BufferBuilder} / {@link ByteBufferBuilder} lifecycle
     * (including exact shared-buffer flush semantics that throw {@code IllegalStateException: Not building!}
     * on interleaved non-fixed RenderTypes), overriding only {@link #endBatch(RenderType)} to
     * build & close the {@link com.mojang.blaze3d.vertex.MeshData} without requiring an OpenGL context.
     */
    private static final class HeadlessRealBufferSource extends MultiBufferSource.BufferSource {
        int finishedBatches = 0;

        HeadlessRealBufferSource(
            ByteBufferBuilder sharedBuffer,
            Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder> fixedBuffers
        ) {
            super(sharedBuffer, fixedBuffers);
        }

        @Override
        public void endBatch(RenderType renderType) {
            com.mojang.blaze3d.vertex.BufferBuilder builder = this.startedBuilders.remove(renderType);
            if (builder != null) {
                com.mojang.blaze3d.vertex.MeshData mesh = builder.build();
                if (mesh != null) {
                    mesh.close();
                    finishedBatches++;
                }
            }
            if (this.lastSharedType == renderType) {
                this.lastSharedType = null;
            }
        }
    }

    private static void runSuite6RealRenderBuffersVertexSubmission() {
        MultiblockEffectsSpec spec = MultiblockEffectsSpec.getEmbedded();
        BlockPos pos = new BlockPos(0, 64, 0);

        // 6a. Prove unfixed interleaved debugQuads + lightning on shared buffer reproduces IllegalStateException: Not building!
        try (ByteBufferBuilder sharedOnly = new ByteBufferBuilder(65536)) {
            HeadlessRealBufferSource unfixedSource = new HeadlessRealBufferSource(
                sharedOnly, new Object2ObjectLinkedOpenHashMap<>()
            );
            PoseStack probePose = new PoseStack();
            Matrix4f mat = probePose.last().pose();
            VertexConsumer solidProbe = unfixedSource.getBuffer(RenderType.debugQuads());
            VertexConsumer glowProbe = unfixedSource.getBuffer(RenderType.lightning());
            boolean reproducedCrash = false;
            try {
                solidProbe.addVertex(mat, 0f, 0f, 0f).setColor(255, 255, 255, 255);
            } catch (IllegalStateException ex) {
                reproducedCrash = ex.getMessage() != null && ex.getMessage().contains("Not building");
            }
            check(reproducedCrash, "P0-1 control check reproduces Not building! when buffers are unfixed & interleaved");
            unfixedSource.endBatch(RenderType.lightning());

            // 6b. Even on unfixed shared-only BufferSource, MultiblockEffectsRenderer's strict per-RenderType batching
            // MUST pass ALL 11x2 = 22 combos with 0 exceptions and balanced PoseStack!
            int combos = 0;
            for (MachineEffectSpec m : spec.animatedByController().values()) {
                for (boolean working : new boolean[]{false, true}) {
                    PoseStack ps = new PoseStack();
                    MultiblockEffectsRenderer.renderSingleMachineForTest(
                        ps, unfixedSource, pos, Direction.NORTH, m, working, working ? 37.5 : 0.0, 0.5f, 48
                    );
                    check(ps.clear(), "P0-1 shared-only BufferSource PoseStack balanced for " + m.code() + " working=" + working);
                    combos++;
                }
            }
            check(combos == 22, "P0-1 exercised all 22/22 machine x state combos on shared-only BufferSource");
            check(unfixedSource.finishedBatches >= 22, "P0-1 produced real vertex batches (" + unfixedSource.finishedBatches + ")");
        }

        // 6c. Real RegisterRenderBuffersEvent fixed buffers -> proves BOTH locked GreenhouseCropRenderer's
        // interleaved debugQuads + lightning pattern (all 3 tiers) AND MultiblockEffectsRenderer (22/22) pass 0 errors!
        Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder> fixedMap = new Object2ObjectLinkedOpenHashMap<>();
        RegisterRenderBuffersEvent regEvent = new RegisterRenderBuffersEvent(fixedMap);
        CurvyMagicClient.onRegisterRenderBuffers(regEvent);
        check(fixedMap.containsKey(RenderType.debugQuads()), "P0-1 debugQuads registered as fixed buffer");
        check(fixedMap.containsKey(RenderType.lightning()), "P0-1 lightning registered as fixed buffer");
        check(fixedMap.containsKey(MultiblockEffectsRenderer.VOXEL_CUBE_RENDER_TYPE), "P0-1 VOXEL_CUBE registered");
        check(fixedMap.containsKey(MultiblockEffectsRenderer.BLOCK_PART_RENDER_TYPE), "P0-1 BLOCK_PART registered");

        // Duplicate registration safety check
        CurvyMagicClient.onRegisterRenderBuffers(regEvent);

        try (ByteBufferBuilder shared = new ByteBufferBuilder(65536)) {
            HeadlessRealBufferSource fixedSource = new HeadlessRealBufferSource(shared, fixedMap);

            // Simulate locked GreenhouseCropRenderer's exact interleaved debugQuads + lightning writes for H1/H2/H3
            for (int tier = 1; tier <= 3; tier++) {
                PoseStack ghPose = new PoseStack();
                Matrix4f mat = ghPose.last().pose();
                VertexConsumer solidVc = fixedSource.getBuffer(RenderType.debugQuads());
                VertexConsumer glowVc = fixedSource.getBuffer(RenderType.lightning());
                solidVc.addVertex(mat, 0f, 0f, 0f).setColor(255, 255, 255, 255);
                solidVc.addVertex(mat, 1f, 0f, 0f).setColor(255, 255, 255, 255);
                solidVc.addVertex(mat, 1f, 1f, 0f).setColor(255, 255, 255, 255);
                solidVc.addVertex(mat, 0f, 1f, 0f).setColor(255, 255, 255, 255);
                glowVc.addVertex(mat, 0f, 0f, 1f).setColor(120, 220, 255, 180);
                glowVc.addVertex(mat, 1f, 0f, 1f).setColor(120, 220, 255, 180);
                glowVc.addVertex(mat, 1f, 1f, 1f).setColor(120, 220, 255, 180);
                glowVc.addVertex(mat, 0f, 1f, 1f).setColor(120, 220, 255, 180);
                fixedSource.endBatch(RenderType.debugQuads());
                fixedSource.endBatch(RenderType.lightning());
                check(ghPose.clear(), "P0-1 GreenhouseCropRenderer tier " + tier + " interleaved vertex submission PASS & PoseStack clear");
            }

            // All 22/22 MultiblockEffectsRenderer combos on fixedSource
            for (MachineEffectSpec m : spec.animatedByController().values()) {
                for (boolean working : new boolean[]{false, true}) {
                    PoseStack ps = new PoseStack();
                    MultiblockEffectsRenderer.renderSingleMachineForTest(
                        ps, fixedSource, pos, Direction.EAST, m, working, working ? 19.25 : 0.0, 0.25f, 24
                    );
                    check(ps.clear(), "P0-1 fixedSource PoseStack balanced for " + m.code() + " working=" + working);
                }
            }
        } finally {
            for (ByteBufferBuilder b : fixedMap.values()) {
                b.close();
            }
        }
    }

    // ── Suite 7: 0.17.7 P1-1 Planting Side-Config In-Bounds Drawer & P2-1 Hint Theme Preservation ──

    private static String inlineLayoutProp(UIElement el, String propName) {
        for (Property<?> p : el.getLayout().getPropertiesList()) {
            if (propName.equals(p.name)) {
                Object v = el.getLayout().getInline(p);
                return v == null ? null : v.toString();
            }
        }
        return null;
    }

    private static UIElement findUiById(UIElement node, String id) {
        if (node == null) return null;
        if (id.equals(node.getId())) return node;
        for (UIElement c : node.getChildren()) {
            UIElement hit = findUiById(c, id);
            if (hit != null) return hit;
        }
        return null;
    }

    private static void runSuite7PlantingSideConfigAndTheme() {
        // 7a. P1-1 planting_hatch_ui side-config tab & drawer positioned strictly in-bounds [0..366] x [0..198]
        UIElement plantingRoot = new UIElement();
        plantingRoot.setId(Mbd2SideConfigUI.ID_PLANTING_ROOT);
        plantingRoot.lss("width", "366", StyleOrigin.INLINE);

        UIElement rightCol = new UIElement();
        rightCol.setId(Mbd2SideConfigUI.ID_PLANTING_RIGHT_COL);
        Label plantingHint = new Label();
        plantingHint.setId(CmnhModernUITheme.ID_PLANTING_HINT);
        plantingHint.lss("width", "164", StyleOrigin.INLINE);
        plantingHint.lss("height", "24", StyleOrigin.INLINE);
        UIElement invCard = new UIElement();
        invCard.setId("cmnh_inv_card");
        UIElement mockInvSlot = new UIElement();
        mockInvSlot.setId("mock_player_slot_0");
        invCard.addChild(mockInvSlot);
        rightCol.addChild(plantingHint);
        rightCol.addChild(invCard);
        plantingRoot.addChild(rightCol);

        Mbd2SideConfigUI.installHatchSideTab(plantingRoot);

        UIElement tabBtn = findUiById(plantingRoot, Mbd2SideConfigUI.ID_TAB_BTN);
        UIElement panel = findUiById(plantingRoot, Mbd2SideConfigUI.ID_PANEL);
        check(tabBtn != null && panel != null, "0.17.7 P1-1: planting tab & drawer installed");
        check("338.0px".equals(inlineLayoutProp(tabBtn, "left")), "0.17.7 P1-1: planting tab left=338px");
        check("6.0px".equals(inlineLayoutProp(tabBtn, "top")), "0.17.7 P1-1: planting tab top=6px");
        check("233.0px".equals(inlineLayoutProp(panel, "left")), "0.17.7 P1-1: planting panel left=233px");
        check("36.0px".equals(inlineLayoutProp(panel, "top")), "0.17.7 P1-1: planting panel top=36px");
        check("78.0px".equals(inlineLayoutProp(panel, "width")), "0.17.7 P1-1: planting panel width=78px");

        // Verify strict containment within [0..366] x [0..198] AND screen bounds for 720p GUI3 (427x240) & 1080p GUI4 (480x270)
        int rootW = 366, rootH = 198;
        int tabL = Mbd2SideConfigUI.PLANTING_TAB_LEFT, tabT = Mbd2SideConfigUI.PLANTING_TAB_TOP;
        int panL = Mbd2SideConfigUI.PLANTING_PANEL_LEFT, panT = Mbd2SideConfigUI.PLANTING_PANEL_TOP;
        int panW = Mbd2SideConfigUI.PANEL_WIDTH, panH = Mbd2SideConfigUI.PANEL_HEIGHT;
        check(tabL >= 0 && tabL + 22 <= rootW && tabT >= 0 && tabT + 22 <= rootH,
            "0.17.7 P1-1: planting tab strictly inside [0..366] x [0..198]");
        check(panL >= 0 && panL + panW <= rootW && panT >= 0 && panT + panH <= rootH,
            "0.17.7 P1-1: planting drawer strictly inside [0..366] x [0..198]");
        for (int[] vp : new int[][]{{427, 240}, {480, 270}}) {
            int ox = (vp[0] - rootW) / 2;
            int oy = (vp[1] - rootH) / 2;
            check(ox + tabL >= 0 && ox + tabL + 22 <= vp[0] && oy + tabT >= 0 && oy + tabT + 22 <= vp[1],
                "0.17.7 P1-1: planting tab 0 clipping on viewport " + vp[0] + "x" + vp[1]);
            check(ox + panL >= 0 && ox + panL + panW <= vp[0] && oy + panT >= 0 && oy + panT + panH <= vp[1],
                "0.17.7 P1-1: planting drawer 0 clipping on viewport " + vp[0] + "x" + vp[1]);
        }

        // Verify all required controls exist inside drawer
        check(findUiById(panel, Mbd2SideConfigUI.ID_CLOSE_BTN) != null, "0.17.7 P1-1: close btn present");
        check(findUiById(panel, Mbd2SideConfigUI.ID_BTN_RESET) != null, "0.17.7 P1-1: reset btn present");
        check(findUiById(panel, Mbd2SideConfigUI.ID_BTN_ALL) != null, "0.17.7 P1-1: clear btn present");
        check(findUiById(panel, Mbd2SideConfigUI.ID_BTN_EJECT) != null, "0.17.7 P1-1: eject btn present");
        check(findUiById(panel, Mbd2SideConfigUI.ID_BTN_PULL) != null, "0.17.7 P1-1: pull btn present");
        for (RelativeSide rel : RelativeSide.values()) {
            check(findUiById(panel, Mbd2SideConfigUI.sideBtnId(rel)) != null,
                "0.17.7 P1-1: side btn present for " + rel.key);
        }

        // Open drawer -> hides & disables occluded rightCol + hint + inventory slots; activates drawer controls
        Mbd2SideConfigUI.applyPlantingDrawerVisibility(plantingRoot, panel, tabBtn, true);
        check("FLEX".equals(inlineLayoutProp(panel, "display")) && panel.isActive(),
            "0.17.7 P1-1: open drawer visible & active");
        check("NONE".equals(inlineLayoutProp(tabBtn, "display")) && !tabBtn.isActive(),
            "0.17.7 P1-1: tab hidden & inactive while open");
        check("NONE".equals(inlineLayoutProp(rightCol, "display")) && !rightCol.isActive(),
            "0.17.7 P1-1: occluded rightCol hidden & inactive while drawer open");
        check(!plantingHint.isActive() && !invCard.isActive() && !mockInvSlot.isActive(),
            "0.17.7 P1-1: occluded hint & inventory slot descendants inactive (no click-through)");
        for (RelativeSide rel : RelativeSide.values()) {
            check(findUiById(panel, Mbd2SideConfigUI.sideBtnId(rel)).isActive(),
                "0.17.7 P1-1: drawer side btn active for " + rel.key);
        }

        // Close drawer -> restores rightCol + hint + inventory slots to visible & active
        Mbd2SideConfigUI.applyPlantingDrawerVisibility(plantingRoot, panel, tabBtn, false);
        check("NONE".equals(inlineLayoutProp(panel, "display")) && !panel.isActive(),
            "0.17.7 P1-1: closed drawer hidden & inactive");
        check("FLEX".equals(inlineLayoutProp(tabBtn, "display")) && tabBtn.isActive(),
            "0.17.7 P1-1: tab restored visible & active");
        check("FLEX".equals(inlineLayoutProp(rightCol, "display")) && rightCol.isActive(),
            "0.17.7 P1-1: rightCol restored visible & active on close");
        check(plantingHint.isActive() && invCard.isActive() && mockInvSlot.isActive(),
            "0.17.7 P1-1: hint & inventory slots restored active on close");

        // 7b. Standard non-planting hatch (176px) MUST preserve legacy left=-80 / tab=-21 and never hide siblings
        UIElement normalRoot = new UIElement();
        normalRoot.setId("item_in_hatch_ui");
        UIElement normalContent = new UIElement();
        normalContent.setId("item_in_hatch_ui_panel");
        Label normalHint = new Label();
        normalHint.setId("item_in_hatch_ui_hint");
        normalHint.lss("width", "172", StyleOrigin.INLINE);
        normalHint.lss("height", "18", StyleOrigin.INLINE);
        normalRoot.addChild(normalContent);
        normalRoot.addChild(normalHint);

        Mbd2SideConfigUI.installHatchSideTab(normalRoot);
        UIElement nTab = findUiById(normalRoot, Mbd2SideConfigUI.ID_TAB_BTN);
        UIElement nPanel = findUiById(normalRoot, Mbd2SideConfigUI.ID_PANEL);
        check("-21.0px".equals(inlineLayoutProp(nTab, "left")), "0.17.7 P1-1: standard hatch keeps tab left=-21px");
        check("-80.0px".equals(inlineLayoutProp(nPanel, "left")), "0.17.7 P1-1: standard hatch keeps panel left=-80px");
        Mbd2SideConfigUI.applyPlantingDrawerVisibility(normalRoot, nPanel, nTab, true);
        check(normalContent.isActive() && normalHint.isActive(),
            "0.17.7 P1-1: standard hatch siblings untouched when drawer opens");

        // 7c. P2-1 CmnhModernUITheme.normalizeHatchHintLabels preserves planting_hatch_ui_hint (164x24)
        //     while normalizing normal *_hint labels to 154x11
        CmnhModernUITheme.normalizeHatchHintLabels(plantingRoot);
        CmnhModernUITheme.normalizeHatchHintLabels(normalRoot);
        check("164.0px".equals(inlineLayoutProp(plantingHint, "width"))
            && "24.0px".equals(inlineLayoutProp(plantingHint, "height")),
            "0.17.7 P2-1: planting_hatch_ui_hint preserves 164x24 two-line size");
        check("154.0px".equals(inlineLayoutProp(normalHint, "width"))
            && "11.0px".equals(inlineLayoutProp(normalHint, "height")),
            "0.17.7 P2-1: standard *_hint normalized to 154x11");
    }
}
