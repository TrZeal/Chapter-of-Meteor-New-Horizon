package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.lang.reflect.Method;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import vazkii.botania.api.BotaniaAPI;
import vazkii.botania.api.brew.Brew;

/**
 * Isolated helper that reads Botania {@link Brew} effects from fluids carrying
 * a Botania brew data component via Botania's public API.
 * Loaded only when the {@code botania} mod is present.
 */
public final class BotaniaBrewHelper {
    private BotaniaBrewHelper() {}

    @Nullable
    public static List<MobEffectInstance> extractBrewEffects(FluidStack fluid) {
        if (fluid == null || fluid.isEmpty()) {
            return null;
        }
        try {
            for (TypedDataComponent<?> entry : fluid.getComponents()) {
                ResourceLocation key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.type());
                if (key == null) continue;
                boolean isBotaniaBrewKey =
                    ("botania".equals(key.getNamespace()) && key.getPath().contains("brew"))
                        || "brew".equals(key.getPath());
                if (!isBotaniaBrewKey) continue;

                Brew brew = resolveBrew(entry.value());
                if (brew != null) {
                    List<MobEffectInstance> effects = brew.getPotionEffects(ItemStack.EMPTY);
                    if (effects != null) {
                        return effects;
                    }
                }
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.debug("Failed to inspect Botania brew component on fluid {}", fluid.getFluid(), t);
        }
        return null;
    }

    @Nullable
    private static Brew resolveBrew(@Nullable Object raw) {
        if (raw == null) return null;
        if (raw instanceof Brew brew) {
            return brew;
        }
        if (raw instanceof Holder<?> holder) {
            Object val = holder.value();
            if (val instanceof Brew brew) {
                return brew;
            }
        }
        if (raw instanceof ResourceLocation id) {
            return lookupBrewById(id);
        }
        if (raw instanceof String str) {
            ResourceLocation id = ResourceLocation.tryParse(str);
            return id != null ? lookupBrewById(id) : null;
        }
        // Gracefully unwrap wrapper records/objects exposing brew() or getBrew()
        for (String methodName : new String[] { "brew", "getBrew" }) {
            try {
                Method m = raw.getClass().getMethod(methodName);
                if (m.getParameterCount() == 0) {
                    Object nested = m.invoke(raw);
                    if (nested != null && nested != raw) {
                        Brew resolved = resolveBrew(nested);
                        if (resolved != null) {
                            return resolved;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // try next accessor
            }
        }
        return null;
    }

    @Nullable
    private static Brew lookupBrewById(ResourceLocation id) {
        try {
            Registry<Brew> registry = BotaniaAPI.instance().getBrewRegistry();
            if (registry == null) return null;
            return registry.get(id);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
