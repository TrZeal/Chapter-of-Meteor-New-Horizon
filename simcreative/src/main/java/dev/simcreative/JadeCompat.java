package dev.simcreative;

import appeng.integration.modules.igtooltip.GridNodeState;
import appeng.me.helpers.IGridConnectedBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Optional Jade integration for the Authority Drive, matching AE2's own
 * "AE2 Network State" tooltip. The state comes from AE2's {@link GridNodeState}
 * and is rendered as the same gray line AE2 shows for its block entities.
 *
 * <p>AE2's Jade integration already registers a grid-state provider for every
 * {@code AEBaseBlockEntity} / {@code AEBaseEntityBlock}. The Authority Port
 * extends {@code AEBaseEntityBlock}, so it gets exactly one line from AE2 and
 * must not be registered here again. The drive's block is not an
 * {@code AEBaseEntityBlock}, so only the drive needs this compatibility
 * provider. Nothing references this class when Jade is not installed.</p>
 */
@WailaPlugin
public final class JadeCompat implements IWailaPlugin {
    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "network_status");
    private static final String TAG_STATE = "gridNodeState";

    @Override
    public void register(IWailaCommonRegistration registration) {
        DataProvider data = new DataProvider();
        registration.registerBlockDataProvider(data, AuthorityDriveBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        ComponentProvider component = new ComponentProvider();
        registration.registerBlockComponent(component, AuthorityDriveBlock.class);
    }

    public static final class DataProvider implements IServerDataProvider<BlockAccessor> {
        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof IGridConnectedBlockEntity host)) return;

            GridNodeState state = GridNodeState.fromNode(host.getActionableNode());
            data.putByte(TAG_STATE, (byte) state.ordinal());
        }
    }

    public static final class ComponentProvider implements IBlockComponentProvider {
        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(TAG_STATE, 1)) return;

            GridNodeState state = GridNodeState.values()[data.getByte(TAG_STATE)];
            tooltip.add(state.textComponent().withStyle(ChatFormatting.GRAY));
        }
    }
}
