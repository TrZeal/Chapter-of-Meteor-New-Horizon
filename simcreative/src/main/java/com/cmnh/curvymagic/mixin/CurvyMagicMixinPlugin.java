package com.cmnh.curvymagic.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Guards optional-mod mixins so CurvyMagic loads cleanly even when Ars Nouveau
 * is absent.
 */
public final class CurvyMagicMixinPlugin implements IMixinConfigPlugin {
    private static final String ARS_ALCHEMICAL_MIXIN =
        "com.cmnh.curvymagic.mixin.AlchemicalSourcelinkTileMixin";
    private static final String MBD2_TRAIT_TYPE_MIXIN =
        "com.cmnh.curvymagic.mixin.SimpleCapabilityTraitTypeMixin";
    private static final String MBD2_ITEM_AUTOIO_MIXIN =
        "com.cmnh.curvymagic.mixin.ItemSlotCapabilityTraitMixin";
    private static final String MBD2_MACHINE_DEF_MIXIN =
        "com.cmnh.curvymagic.mixin.Mbd2MachineDefinitionMixin";
    private static final String ARCANEGRID_SPIRIT_MIXIN =
        "com.cmnh.curvymagic.mixin.SpiritCensusMixin";
    private static final String AD_ASTRA_ROCKET_MIXIN =
        "com.cmnh.curvymagic.mixin.AdAstraRocketMixin";
    private static final String AD_ASTRA_MOD_UTILS_MIXIN =
        "com.cmnh.curvymagic.mixin.AdAstraModUtilsMixin";
    private static final String AD_ASTRA_PACKETS_MIXIN =
        "com.cmnh.curvymagic.mixin.AdAstraPacketsMixin";
    private static final String AD_ASTRA_NASA_WORKBENCH_MIXIN =
        "com.cmnh.curvymagic.mixin.AdAstraNasaWorkbenchMixin";

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (ARS_ALCHEMICAL_MIXIN.equals(mixinClassName)) {
            return isModPresent("ars_nouveau") && isClassAvailable(targetClassName);
        }
        if (MBD2_TRAIT_TYPE_MIXIN.equals(mixinClassName)
            || MBD2_ITEM_AUTOIO_MIXIN.equals(mixinClassName)
            || MBD2_MACHINE_DEF_MIXIN.equals(mixinClassName)) {
            return isModPresent("mbd2") && isClassAvailable(targetClassName);
        }
        if (ARCANEGRID_SPIRIT_MIXIN.equals(mixinClassName)) {
            return isModPresent("arcanegrid");
        }
        if (AD_ASTRA_ROCKET_MIXIN.equals(mixinClassName)
            || AD_ASTRA_MOD_UTILS_MIXIN.equals(mixinClassName)
            || AD_ASTRA_PACKETS_MIXIN.equals(mixinClassName)
            || AD_ASTRA_NASA_WORKBENCH_MIXIN.equals(mixinClassName)) {
            return isModPresent("ad_astra") && isClassAvailable(targetClassName);
        }
        return true;
    }

    private static boolean isModPresent(String modId) {
        try {
            return FMLLoader.getLoadingModList() != null
                && FMLLoader.getLoadingModList().getModFileById(modId) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isClassAvailable(String className) {
        if (className == null || className.isEmpty()) return false;
        try {
            String res = className.replace('.', '/') + ".class";
            ClassLoader cl = CurvyMagicMixinPlugin.class.getClassLoader();
            return cl != null && cl.getResource(res) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
