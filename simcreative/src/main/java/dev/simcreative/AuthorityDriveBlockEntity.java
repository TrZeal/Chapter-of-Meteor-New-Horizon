package dev.simcreative;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.storage.MEStorage;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.StorageCell;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.client.render.model.DriveModelData;
import appeng.me.helpers.BlockEntityNodeListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 权能驱动器：AE2 ME 驱动器造型的 10 个单元槽，右侧 1 格读取权能绑定卡。
 * 绑定卡由同一 ME 网络上的权能驱动器共享：任何一台在线驱动器上的绑定卡
 * 都会为该网络里所有在线驱动器上的单元授权。
 */
public class AuthorityDriveBlockEntity extends AENetworkedBlockEntity implements Container, MenuProvider, IChestOrDrive {
    public static final int UNIT_SLOTS = 10;
    public static final int CARD_SLOT = 10;
    public static final int SIZE = UNIT_SLOTS + 1;

    private static final Set<AuthorityDriveBlockEntity> LOADED = ConcurrentHashMap.newKeySet();

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    /**
     * Client-side visual state, sent through AE2's {@code writeToStream}/{@code readFromStream}
     * path just like {@code DriveBlockEntity}. AE2's drive does not send the real inventory to
     * clients; it only sends the item type per slot and the cell state, which is enough for the
     * baked cell models and LEDs. Keeping the full item list client-side out of sync is also why
     * the old vanilla update-tag approach never refreshed the rendered cells reliably.
     */
    private boolean clientSideOnline;
    private final Item[] clientSideCellItems = new Item[UNIT_SLOTS];
    private final CellState[] clientSideCellStates = new CellState[UNIT_SLOTS];

    public AuthorityDriveBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DRIVE_BE.get(), pos, state);
        for (int i = 0; i < UNIT_SLOTS; i++) {
            clientSideCellStates[i] = CellState.ABSENT;
        }
    }

    public static Set<AuthorityDriveBlockEntity> loaded() {
        return Collections.unmodifiableSet(LOADED);
    }

    /** Server shutdown invalidates every cached index entry; worlds re-index through setLevel on load. */
    public static void clearLoaded() {
        LOADED.clear();
    }

    @Override
    protected IManagedGridNode createMainNode() {
        return GridHelper.createManagedNode(this, BlockEntityNodeListener.INSTANCE)
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(1.0);
    }

    @Override
    public void setLevel(Level level) {
        if (this.level instanceof ServerLevel) LOADED.remove(this);
        super.setLevel(level);
        if (level instanceof ServerLevel) LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        LOADED.remove(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        LOADED.remove(this);
        super.onChunkUnloaded();
    }

    @Override
    public void saveChanges() {
        setChanged();
    }

    public boolean isOperational() {
        return level != null && !level.isClientSide && !isRemoved() && level.isLoaded(worldPosition)
                && getMainNode().isReady() && getMainNode().isActive() && getMainNode().isPowered();
    }

    @Override
    public IGridNode getActionableNode() {
        return getMainNode().getNode();
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        if (level instanceof ServerLevel) {
            setChanged();
        }
    }

    public IGrid gridOrNull() {
        return isOperational() ? getMainNode().getGrid() : null;
    }

    /** Whether this drive's own card slot binds the player (network sharing is in AuthorityService). */
    public boolean authorizes(java.util.UUID playerId) {
        if (playerId == null) return false;
        ItemStack card = items.get(CARD_SLOT);
        return card.getItem() instanceof ModItems.BindingCardItem
                && DiskData.isBound(card, playerId);
    }

    public static boolean isValidSlot(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SIZE) return false;
        if (stack.isEmpty()) return true;
        if (slot == CARD_SLOT) return stack.getItem() instanceof ModItems.BindingCardItem;
        return stack.getItem() instanceof ModItems.GeneralDiskItem
                || stack.getItem() instanceof ModItems.AbilityUnitItem
                || stack.getItem() instanceof ModItems.CreativeUnitItem;
    }

    public void dropContents() {
        if (level == null) return;
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) Block.popResource(level, worldPosition, stack);
            items.set(i, ItemStack.EMPTY);
        }
    }

    @Override
    public int getContainerSize() { return SIZE; }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) if (!stack.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) { return slot >= 0 && slot < SIZE ? items.get(slot) : ItemStack.EMPTY; }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= SIZE || amount <= 0) return ItemStack.EMPTY;
        ItemStack stack = items.get(slot);
        ItemStack out = stack.split(amount);
        if (!out.isEmpty()) setChanged();
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 0 || slot >= SIZE) return ItemStack.EMPTY;
        ItemStack out = items.get(slot);
        items.set(slot, ItemStack.EMPTY);
        return out;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SIZE) return;
        if (!isValidSlot(slot, stack)) return;
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isValidSlot(slot, stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < SIZE; i++) items.set(i, ItemStack.EMPTY);
        setChanged();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        markForUpdate();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        // The client only receives the compact visual state through readFromStream.
        if (level == null || !level.isClientSide) {
            ContainerHelper.loadAllItems(tag, items, registries);
        }
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf buf) {
        super.writeToStream(buf);

        // Same compact format as AE2's DriveBlockEntity: one int with ten 3-bit cell
        // states plus the online flag, followed by one item id per slot (0 = empty).
        boolean online = getMainNode().isOnline();
        clientSideOnline = online;
        int packed = online ? Integer.MIN_VALUE : 0;
        for (int i = 0; i < UNIT_SLOTS; i++) {
            CellState state = calculateCellState(items.get(i));
            clientSideCellStates[i] = state;
            packed |= state.ordinal() << (i * 3);
        }
        buf.writeInt(packed);
        for (int i = 0; i < UNIT_SLOTS; i++) {
            ItemStack stack = items.get(i);
            Item item = stack.isEmpty() ? null : stack.getItem();
            clientSideCellItems[i] = item;
            buf.writeVarInt(item == null ? 0 : BuiltInRegistries.ITEM.getId(item));
        }
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf buf) {
        boolean changed = super.readFromStream(buf);

        int packed = buf.readInt();
        boolean online = (packed & Integer.MIN_VALUE) != 0;
        if (online != clientSideOnline) {
            clientSideOnline = online;
            changed = true;
        }

        CellState[] states = CellState.values();
        for (int i = 0; i < UNIT_SLOTS; i++) {
            int ordinal = (packed >>> (i * 3)) & 7;
            CellState state = ordinal < states.length ? states[ordinal] : CellState.ABSENT;
            if (state != clientSideCellStates[i]) {
                clientSideCellStates[i] = state;
                changed = true;
            }
        }

        for (int i = 0; i < UNIT_SLOTS; i++) {
            int itemId = buf.readVarInt();
            Item item = itemId == 0 ? null : BuiltInRegistries.ITEM.byId(itemId);
            if (item != clientSideCellItems[i]) {
                clientSideCellItems[i] = item;
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Feeds our ten real slots into AE2's own DriveBakedModel. AE2 then renders
     * the original recessed drive chassis and places the cell models inside it.
     */
    @Override
    public ModelData getModelData() {
        Item[] slots = new Item[UNIT_SLOTS];
        for (int i = 0; i < UNIT_SLOTS; i++) slots[i] = getCellItem(i);
        return DriveModelData.create(slots);
    }

    @Override
    public int getCellCount() {
        return UNIT_SLOTS;
    }

    @Override
    public CellState getCellStatus(int slot) {
        if (slot < 0 || slot >= UNIT_SLOTS) return CellState.ABSENT;
        if (level != null && level.isClientSide) {
            CellState state = clientSideCellStates[slot];
            return state != null ? state : CellState.ABSENT;
        }
        return calculateCellState(items.get(slot));
    }

    private static CellState calculateCellState(ItemStack stack) {
        if (stack.isEmpty()) return CellState.ABSENT;
        if (stack.getItem() instanceof ModItems.GeneralDiskItem disk) {
            int available = DiskData.entries(stack).size();
            int learned = DiskData.learned(stack).size();
            if (available == 0 && learned == 0) return CellState.EMPTY;
            if (learned == 0 && available >= disk.capacity()) return CellState.TYPES_FULL;
            return CellState.NOT_EMPTY;
        }
        if (stack.getItem() instanceof ModItems.AbilityUnitItem) {
            return DiskData.entries(stack).isEmpty() ? CellState.EMPTY : CellState.NOT_EMPTY;
        }
        if (stack.getItem() instanceof ModItems.CreativeUnitItem) {
            return CellState.NOT_EMPTY;
        }
        return CellState.ABSENT;
    }

    @Override
    public boolean isPowered() {
        if (level != null && level.isClientSide) return clientSideOnline;
        return getMainNode().isOnline();
    }

    @Override
    public boolean isCellBlinking(int slot) {
        return false;
    }

    @Override
    public Item getCellItem(int slot) {
        if (slot < 0 || slot >= UNIT_SLOTS) return null;
        if (level != null && level.isClientSide) return clientSideCellItems[slot];
        ItemStack stack = items.get(slot);
        return stack.isEmpty() ? null : stack.getItem();
    }

    @Override
    public MEStorage getCellInventory(int slot) {
        return null;
    }

    @Override
    public StorageCell getOriginalCellInventory(int slot) {
        return null;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.simcreative.authority_drive");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new AuthorityDriveMenu(containerId, inventory, this);
    }
}
