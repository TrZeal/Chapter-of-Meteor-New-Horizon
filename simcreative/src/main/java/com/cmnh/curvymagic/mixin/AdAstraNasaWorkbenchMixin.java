package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.ascension.AscensionFlightService;
import earth.terrarium.adastra.common.blockentities.machines.NasaWorkbenchBlockEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Verifies genuine {@code ad_astra:tier_1_rocket} crafting inside the NASA Workbench (spec 11.3):
 * <ol>
 *   <li>All 14 input slots {@code 0..13} must be non-empty at HEAD, with slot 3 holding
 *       {@code kubejs:magic_field_shield_1}.</li>
 *   <li>At RETURN, all 14 slots must have genuinely consumed {@code >= 1} of their HEAD item
 *       (including {@code >= 1} {@code kubejs:magic_field_shield_1} in slot 3).</li>
 *   <li>Actual {@code ad_astra:tier_1_rocket} output must be observed across world drop,
 *       player inventory/cursor, workbench output slot, or adjacent hopper/container extraction
 *       (never relying on preview slot 14 alone or unrelated item pickup).</li>
 * </ol>
 */
@Mixin(value = NasaWorkbenchBlockEntity.class, remap = false)
public abstract class AdAstraNasaWorkbenchMixin {
    @Unique
    private static final int INPUT_SLOT_COUNT = 14;

    @Unique
    private static final int SHIELD_SLOT_INDEX = 3;

    @Unique
    private static final int PREVIEW_SLOT_INDEX = 14;

    @Unique
    private static final String TIER_1_ROCKET_ID = "ad_astra:tier_1_rocket";

    @Unique
    private static final String TIER_1_SHIELD_ID = "kubejs:magic_field_shield_1";

    @Unique
    private boolean curvymagic$craftArmed = false;

    @Unique
    private boolean curvymagic$previewWasTier1 = false;

    @Unique
    private final String[] curvymagic$beforeInputIds = new String[INPUT_SLOT_COUNT];

    @Unique
    private final int[] curvymagic$beforeInputCounts = new int[INPUT_SLOT_COUNT];

    @Unique
    private final Set<UUID> curvymagic$beforeDroppedT1 = new HashSet<>();

    @Unique
    private final Map<UUID, Integer> curvymagic$beforePlayerT1 = new HashMap<>();

    @Unique
    private final Map<BlockPos, Integer> curvymagic$beforeNeighborT1 = new HashMap<>();

    @Unique
    private int curvymagic$beforeExtraSlotT1 = 0;

    @Inject(method = "craft", at = @At("HEAD"), require = 0)
    private void curvymagic$beforeNasaCraft(CallbackInfo ci) {
        this.curvymagic$craftArmed = false;
        this.curvymagic$previewWasTier1 = false;
        this.curvymagic$beforeDroppedT1.clear();
        this.curvymagic$beforePlayerT1.clear();
        this.curvymagic$beforeNeighborT1.clear();
        this.curvymagic$beforeExtraSlotT1 = 0;

        BlockEntity self = (BlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        for (int i = 0; i < INPUT_SLOT_COUNT; i++) {
            ItemStack stack = curvymagic$readSlot(serverLevel, self, i);
            if (stack.isEmpty() || stack.getCount() <= 0) {
                return;
            }
            String id = curvymagic$itemId(stack);
            if (id == null) {
                return;
            }
            this.curvymagic$beforeInputIds[i] = id;
            this.curvymagic$beforeInputCounts[i] = stack.getCount();
        }

        if (!TIER_1_SHIELD_ID.equals(this.curvymagic$beforeInputIds[SHIELD_SLOT_INDEX])) {
            return;
        }

        ItemStack preview = curvymagic$readSlot(serverLevel, self, PREVIEW_SLOT_INDEX);
        this.curvymagic$previewWasTier1 = curvymagic$isTier1Rocket(preview);
        this.curvymagic$beforeExtraSlotT1 = curvymagic$countExtraOutputSlotsT1(serverLevel, self);

        BlockPos pos = self.getBlockPos();
        AABB dropBox = new AABB(pos).inflate(3.5, 4.0, 3.5);
        for (ItemEntity itemEntity : serverLevel.getEntitiesOfClass(ItemEntity.class, dropBox)) {
            if (curvymagic$isTier1Rocket(itemEntity.getItem())) {
                this.curvymagic$beforeDroppedT1.add(itemEntity.getUUID());
            }
        }
        for (ServerPlayer sp : serverLevel.players()) {
            if (sp.isAlive() && sp.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 256.0) {
                this.curvymagic$beforePlayerT1.put(sp.getUUID(), curvymagic$countPlayerT1(sp));
            }
        }
        for (BlockPos adj : curvymagic$adjacentContainerPositions(pos)) {
            this.curvymagic$beforeNeighborT1.put(adj, curvymagic$countHandlerT1(serverLevel, adj));
        }

        this.curvymagic$craftArmed = true;
    }

    @Inject(method = "craft", at = @At("RETURN"), require = 0)
    private void curvymagic$afterNasaCraft(CallbackInfo ci) {
        if (!this.curvymagic$craftArmed) {
            return;
        }
        this.curvymagic$craftArmed = false;

        BlockEntity self = (BlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel serverLevel)) {
            curvymagic$clearTransientSnapshots();
            return;
        }

        boolean all14Consumed = true;
        boolean shieldSlotConsumed = false;
        for (int i = 0; i < INPUT_SLOT_COUNT; i++) {
            ItemStack afterStack = curvymagic$readSlot(serverLevel, self, i);
            int beforeCount = this.curvymagic$beforeInputCounts[i];
            String beforeId = this.curvymagic$beforeInputIds[i];
            boolean slotReduced;
            if (afterStack.isEmpty()) {
                slotReduced = beforeCount >= 1;
            } else {
                String afterId = curvymagic$itemId(afterStack);
                slotReduced = beforeId != null && beforeId.equals(afterId) && afterStack.getCount() <= beforeCount - 1;
            }
            if (!slotReduced) {
                all14Consumed = false;
                break;
            }
            if (i == SHIELD_SLOT_INDEX && TIER_1_SHIELD_ID.equals(beforeId)) {
                shieldSlotConsumed = true;
            }
        }

        BlockPos pos = self.getBlockPos();
        boolean spawnedNewT1 = false;
        AABB dropBox = new AABB(pos).inflate(3.5, 4.0, 3.5);
        for (ItemEntity itemEntity : serverLevel.getEntitiesOfClass(ItemEntity.class, dropBox)) {
            if (!this.curvymagic$beforeDroppedT1.contains(itemEntity.getUUID())
                && curvymagic$isTier1Rocket(itemEntity.getItem())) {
                spawnedNewT1 = true;
                break;
            }
        }

        boolean playerGainedT1 = false;
        ServerPlayer gainingPlayer = null;
        for (Map.Entry<UUID, Integer> entry : this.curvymagic$beforePlayerT1.entrySet()) {
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(entry.getKey());
            if (sp != null && sp.level() == serverLevel && curvymagic$countPlayerT1(sp) > entry.getValue()) {
                playerGainedT1 = true;
                gainingPlayer = sp;
                break;
            }
        }

        boolean extraSlotGainedT1 = curvymagic$countExtraOutputSlotsT1(serverLevel, self) > this.curvymagic$beforeExtraSlotT1;

        boolean neighborGainedT1 = false;
        for (Map.Entry<BlockPos, Integer> entry : this.curvymagic$beforeNeighborT1.entrySet()) {
            if (curvymagic$countHandlerT1(serverLevel, entry.getKey()) > entry.getValue()) {
                neighborGainedT1 = true;
                break;
            }
        }

        curvymagic$clearTransientSnapshots();

        boolean actualOutputProduced = spawnedNewT1 || playerGainedT1 || extraSlotGainedT1 || neighborGainedT1;
        if (all14Consumed && shieldSlotConsumed && actualOutputProduced) {
            ServerPlayer exactOperator = curvymagic$findExactMenuOperator(serverLevel, self, pos);
            if (exactOperator == null && gainingPlayer != null) {
                exactOperator = gainingPlayer;
            }
            AscensionFlightService.onNasaWorkbenchCraftedT1(serverLevel, pos, exactOperator);
        }
    }

    @Unique
    private void curvymagic$clearTransientSnapshots() {
        this.curvymagic$beforeDroppedT1.clear();
        this.curvymagic$beforePlayerT1.clear();
        this.curvymagic$beforeNeighborT1.clear();
        this.curvymagic$beforeExtraSlotT1 = 0;
    }

    @Unique
    @Nullable
    private static String curvymagic$itemId(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? null : key.toString();
    }

    @Unique
    private static int curvymagic$countPlayerT1(ServerPlayer player) {
        int total = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (curvymagic$isTier1Rocket(st)) {
                total += st.getCount();
            }
        }
        if (player.containerMenu != null) {
            ItemStack carried = player.containerMenu.getCarried();
            if (curvymagic$isTier1Rocket(carried)) {
                total += carried.getCount();
            }
        }
        return total;
    }

    @Unique
    private static int curvymagic$countExtraOutputSlotsT1(ServerLevel level, BlockEntity self) {
        int total = 0;
        if (self instanceof Container c) {
            for (int s = PREVIEW_SLOT_INDEX + 1; s < c.getContainerSize(); s++) {
                ItemStack st = c.getItem(s);
                if (curvymagic$isTier1Rocket(st)) {
                    total += st.getCount();
                }
            }
            return total;
        }
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, self.getBlockPos(), null);
        if (handler != null) {
            for (int s = PREVIEW_SLOT_INDEX + 1; s < handler.getSlots(); s++) {
                ItemStack st = handler.getStackInSlot(s);
                if (curvymagic$isTier1Rocket(st)) {
                    total += st.getCount();
                }
            }
        }
        return total;
    }

    @Unique
    private static BlockPos[] curvymagic$adjacentContainerPositions(BlockPos pos) {
        Direction[] dirs = Direction.values();
        BlockPos[] out = new BlockPos[dirs.length + 1];
        for (int i = 0; i < dirs.length; i++) {
            out[i] = pos.relative(dirs[i]).immutable();
        }
        out[dirs.length] = pos.below(2).immutable();
        return out;
    }

    @Unique
    private static int curvymagic$countHandlerT1(ServerLevel level, BlockPos targetPos) {
        if (!level.isLoaded(targetPos)) return 0;
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, null);
        if (handler == null) return 0;
        int total = 0;
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack st = handler.getStackInSlot(i);
            if (curvymagic$isTier1Rocket(st)) {
                total += st.getCount();
            }
        }
        return total;
    }

    @Unique
    private static ItemStack curvymagic$readSlot(ServerLevel level, BlockEntity be, int slot) {
        if (be instanceof Container container) {
            if (slot >= 0 && slot < container.getContainerSize()) {
                return container.getItem(slot);
            }
            return ItemStack.EMPTY;
        }
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, be.getBlockPos(), null);
        if (handler != null && slot >= 0 && slot < handler.getSlots()) {
            return handler.getStackInSlot(slot);
        }
        try {
            Method m = be.getClass().getMethod("getItem", int.class);
            Object res = m.invoke(be, slot);
            if (res instanceof ItemStack stack) {
                return stack;
            }
        } catch (Throwable ignored) {
        }
        return ItemStack.EMPTY;
    }

    @Unique
    private static boolean curvymagic$isTier1Rocket(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && TIER_1_ROCKET_ID.equals(key.toString());
    }

    @Unique
    @Nullable
    private static ServerPlayer curvymagic$findExactMenuOperator(ServerLevel level, BlockEntity self, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive()) {
                continue;
            }
            AbstractContainerMenu menu = player.containerMenu;
            if (menu == null || !menu.getClass().getSimpleName().contains("NasaWorkbench")) {
                continue;
            }
            if (curvymagic$menuMatchesWorkbench(menu, self, pos)) {
                return player;
            }
        }
        return null;
    }

    @Unique
    private static boolean curvymagic$menuMatchesWorkbench(AbstractContainerMenu menu, BlockEntity self, BlockPos pos) {
        for (String methodName : new String[]{"getEntity", "entity", "getBlockEntity", "blockEntity", "getMachine", "getPos", "getBlockPos"}) {
            try {
                Method m = menu.getClass().getMethod(methodName);
                Object val = m.invoke(menu);
                if (val == self) {
                    return true;
                }
                if (val instanceof BlockEntity be && pos.equals(be.getBlockPos()) && be.getLevel() == self.getLevel()) {
                    return true;
                }
                if (val instanceof BlockPos bp && pos.equals(bp)) {
                    return true;
                }
            } catch (Throwable ignored) {
                // try next candidate
            }
        }

        Class<?> cur = menu.getClass();
        while (cur != null && cur != Object.class) {
            for (Field f : cur.getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Object val = f.get(menu);
                    if (val == self) {
                        return true;
                    }
                    if (val instanceof BlockEntity be && pos.equals(be.getBlockPos()) && be.getLevel() == self.getLevel()) {
                        return true;
                    }
                    if (val instanceof BlockPos bp && pos.equals(bp)) {
                        return true;
                    }
                    if (val instanceof ContainerLevelAccess access) {
                        Boolean matched = access.evaluate((lvl, bp) -> lvl == self.getLevel() && pos.equals(bp), Boolean.FALSE);
                        if (Boolean.TRUE.equals(matched)) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {
                    // skip inaccessible field
                }
            }
            cur = cur.getSuperclass();
        }
        return false;
    }
}
