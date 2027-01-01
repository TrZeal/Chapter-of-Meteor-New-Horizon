package com.cmnh.curvymagic.ascension;

import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the 7 ordinary recipe-item Dimensional Eyes under the {@code cmnh} namespace
 * (spec 11.2 / ABBA). Eyes store no custom dimension data; route, orbit, and prerequisite
 * resolution are strictly server-side authoritative.
 */
public final class AscensionItems {
    public static final String NAMESPACE = "cmnh";

    public static final ResourceLocation STATION_CONTROLLER_ID =
        ResourceLocation.fromNamespaceAndPath(NAMESPACE, "dimensional_ascension_station");

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NAMESPACE);

    public static final DeferredItem<Item> EYE_THE_NETHER = registerEye("eye_the_nether", Rarity.UNCOMMON);
    public static final DeferredItem<Item> EYE_THE_END = registerEye("eye_the_end", Rarity.UNCOMMON);
    public static final DeferredItem<Item> EYE_MOON = registerEye("eye_moon", Rarity.RARE);
    public static final DeferredItem<Item> EYE_MARS = registerEye("eye_mars", Rarity.RARE);
    public static final DeferredItem<Item> EYE_VENUS = registerEye("eye_venus", Rarity.RARE);
    public static final DeferredItem<Item> EYE_MERCURY = registerEye("eye_mercury", Rarity.RARE);
    public static final DeferredItem<Item> EYE_GLACIO = registerEye("eye_glacio", Rarity.EPIC);

    public static final List<DeferredItem<Item>> ALL_EYES = List.of(
        EYE_THE_NETHER,
        EYE_THE_END,
        EYE_MOON,
        EYE_MARS,
        EYE_VENUS,
        EYE_MERCURY,
        EYE_GLACIO
    );

    public static final Set<String> ALL_EYE_IDS = Set.of(
        "cmnh:eye_the_nether",
        "cmnh:eye_the_end",
        "cmnh:eye_moon",
        "cmnh:eye_mars",
        "cmnh:eye_venus",
        "cmnh:eye_mercury",
        "cmnh:eye_glacio"
    );

    private AscensionItems() {}

    private static DeferredItem<Item> registerEye(String path, Rarity rarity) {
        return ITEMS.register(path, () -> new Item(new Item.Properties().rarity(rarity)));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    public static boolean isDimensionalEye(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return isDimensionalEyeId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static boolean isDimensionalEyeId(@Nullable ResourceLocation id) {
        return id != null && ALL_EYE_IDS.contains(id.toString());
    }
}
