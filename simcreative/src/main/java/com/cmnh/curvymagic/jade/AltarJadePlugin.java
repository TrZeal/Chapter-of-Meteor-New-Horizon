package com.cmnh.curvymagic.jade;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.bridge.ManaHatchBridge;
import com.cmnh.curvymagic.client.JadeCenteredProgressStyle;
import com.cmnh.curvymagic.nailong.NailongControllerManager;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.cmnh.curvymagic.space.SpaceMultiblockEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

/**
 * Minimal Jade {@link WailaPlugin} entry point backed by {@link KjsJadeBridge}.
 *
 * <p>All CMNH block data collection, copywriting, colors, and progress bar definitions
 * live natively in KubeJS scripts (hot-reloadable via {@code /reload}) and render
 * directly through Jade's official {@link IElementHelper} with native styling.</p>
 */
@WailaPlugin
public final class AltarJadePlugin implements IWailaPlugin {
    public static final ResourceLocation UID_KJS_JADE =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "kjs_jade");
    public static final ResourceLocation UID_CLEANUP =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "cleanup_builtin");

    private static final ResourceLocation ID_INFUSION =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_infusion_altar");
    private static final ResourceLocation ID_AWAKENING =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_awakening_altar");
    private static final ResourceLocation ID_DIMENSIONAL_ASCENSION =
        ResourceLocation.fromNamespaceAndPath("cmnh", "dimensional_ascension_station");
    private static final ResourceLocation ID_GREENHOUSE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "starlight_greenhouse");
    private static final ResourceLocation ID_SOURCE_HATCH =
        ResourceLocation.fromNamespaceAndPath("cmnh", "source_input_hatch");
    private static final ResourceLocation ID_FLUID_HATCH =
        ResourceLocation.fromNamespaceAndPath("cmnh", "fluid_input_hatch");
    private static final ResourceLocation ID_ENERGY_HATCH =
        ResourceLocation.fromNamespaceAndPath("cmnh", "energy_input_hatch");

    private static final ResourceLocation MBD2_RECIPE_LOGIC_UID =
        ResourceLocation.fromNamespaceAndPath("mbd2", "recipe_logic_provider");
    private static final ResourceLocation MBD2_MULTIBLOCK_UID =
        ResourceLocation.fromNamespaceAndPath("mbd2", "multiblock_provider");
    private static final ResourceLocation FLUID_STORAGE_DEFAULT_UID =
        ResourceLocation.withDefaultNamespace("fluid_storage.default");
    private static final ResourceLocation ENERGY_STORAGE_DEFAULT_UID =
        ResourceLocation.withDefaultNamespace("energy_storage.default");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new KjsServerDataProvider(), BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new KjsClientComponentProvider(), Block.class);
        registration.registerBlockComponent(new CleanupComponentProvider(), Block.class);
    }

    private static boolean isCmnhManagedBlock(ResourceLocation id) {
        return HatchSideConfigManager.isGreenhouseControllerId(id)
            || NailongControllerManager.isNailongControllerId(id)
            || SpaceMultiblockEngine.isSpaceControllerId(id)
            || ID_INFUSION.equals(id)
            || ID_AWAKENING.equals(id)
            || ID_DIMENSIONAL_ASCENSION.equals(id)
            || HatchSideConfigManager.isManagedHatchId(id);
    }

    public static final class KjsServerDataProvider implements IServerDataProvider<BlockAccessor> {
        @Override
        public ResourceLocation getUid() {
            return UID_KJS_JADE;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(accessor.getBlock());
            if (!KjsJadeBridge.hasCallback(id)) return;
            KjsJadeBridge.populate(id, accessor, data);
        }
    }

    public static final class KjsClientComponentProvider implements IBlockComponentProvider {
        @Override
        public ResourceLocation getUid() {
            return UID_KJS_JADE;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag root = accessor.getServerData();
            if (!root.contains(KjsJadeBridge.TAG_ENTRIES, Tag.TAG_LIST)) return;
            ListTag list = root.getList(KjsJadeBridge.TAG_ENTRIES, Tag.TAG_COMPOUND);
            if (list.isEmpty()) return;

            IElementHelper helper = IElementHelper.get();
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                String type = entry.getString("t");
                String text = entry.getString("s");
                if (KjsJadeBridge.TYPE_TEXT.equals(type)) {
                    tooltip.add(Component.literal(text));
                } else if (KjsJadeBridge.TYPE_BAR.equals(type)) {
                    float ratio = Math.max(0.0f, Math.min(1.0f, entry.getFloat("r")));
                    int color = entry.getInt("c");
                    tooltip.add(helper.progress(
                        ratio,
                        Component.literal(text).withStyle(ChatFormatting.WHITE),
                        JadeCenteredProgressStyle.solid(color),
                        BoxStyle.getNestedBox(),
                        true
                    ));
                }
            }
        }
    }

    public static final class CleanupComponentProvider implements IBlockComponentProvider {
        @Override
        public ResourceLocation getUid() {
            return UID_CLEANUP;
        }

        @Override
        public int getDefaultPriority() {
            return 9999;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(accessor.getBlock());
            if (!isCmnhManagedBlock(id)) return;

            tooltip.remove(MBD2_RECIPE_LOGIC_UID);
            tooltip.remove(MBD2_MULTIBLOCK_UID);
            tooltip.remove(JadeIds.UNIVERSAL_PROGRESS);

            if (ManaHatchBridge.MANA_HATCH_ID.equals(id)
                || ID_FLUID_HATCH.equals(id)
                || ID_SOURCE_HATCH.equals(id)) {
                tooltip.remove(JadeIds.UNIVERSAL_FLUID_STORAGE);
                tooltip.remove(JadeIds.UNIVERSAL_FLUID_STORAGE_DEFAULT);
                tooltip.remove(JadeIds.UNIVERSAL_FLUID_STORAGE_DETAILED);
                tooltip.remove(FLUID_STORAGE_DEFAULT_UID);
            } else if (NailongControllerManager.isNailongControllerId(id)) {
                tooltip.remove(JadeIds.UNIVERSAL_FLUID_STORAGE);
                tooltip.remove(JadeIds.UNIVERSAL_FLUID_STORAGE_DEFAULT);
                tooltip.remove(JadeIds.UNIVERSAL_FLUID_STORAGE_DETAILED);
                tooltip.remove(FLUID_STORAGE_DEFAULT_UID);
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE);
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE_DEFAULT);
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE_DETAILED);
                tooltip.remove(ENERGY_STORAGE_DEFAULT_UID);
            } else if (ID_ENERGY_HATCH.equals(id)) {
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE);
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE_DEFAULT);
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE_DETAILED);
                tooltip.remove(ENERGY_STORAGE_DEFAULT_UID);
            }
        }
    }
}
