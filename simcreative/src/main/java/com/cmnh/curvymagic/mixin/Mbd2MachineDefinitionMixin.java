package com.cmnh.curvymagic.mixin;

import com.lowdragmc.mbd2.api.recipe.MBDRecipeType;
import com.lowdragmc.mbd2.common.machine.definition.MBDMachineDefinition;
import com.lowdragmc.mbd2.common.machine.definition.config.ConfigRecipeLogicSettings;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tightly scoped exclusively to {@code cmnh:dimensional_ascension_station} and
 * {@code cmnh:dimensional_ascension_eye}: allows the disabled-logic station controller to report
 * {@code runsRecipeType(dimensional_ascension_eye) == true} so MBD2's native
 * {@code MBDRecipeTypeCategory} picks the controller as both category icon and catalyst without
 * enabling MBD2's runtime recipe logic or affecting any other MBD2 machine definition.
 */
@Mixin(value = MBDMachineDefinition.class, remap = false)
public abstract class Mbd2MachineDefinitionMixin {
    @Unique
    private static final ResourceLocation CMNH_STATION_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "dimensional_ascension_station");

    @Unique
    private static final ResourceLocation CMNH_EYE_RECIPE_TYPE_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "dimensional_ascension_eye");

    @Shadow
    protected ConfigRecipeLogicSettings recipeLogicSettings;

    @Inject(method = "runsRecipeType", at = @At("RETURN"), cancellable = true)
    private void cmnh$includeDisabledAdditionalRecipeTypes(
        MBDRecipeType recipeType,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (cir.getReturnValueZ()
            || recipeType == null
            || recipeType == MBDRecipeType.DUMMY
            || this.recipeLogicSettings == null
            || this.recipeLogicSettings.isEnable()) {
            return;
        }
        MBDMachineDefinition self = (MBDMachineDefinition) (Object) this;
        if (!CMNH_STATION_ID.equals(self.id())
            || !CMNH_EYE_RECIPE_TYPE_ID.equals(recipeType.getRegistryName())) {
            return;
        }
        for (ConfigRecipeLogicSettings extra : this.recipeLogicSettings.additionalRecipeLogics()) {
            if (extra != null && extra.getRecipeType() == recipeType) {
                cir.setReturnValue(true);
                return;
            }
        }
    }
}
