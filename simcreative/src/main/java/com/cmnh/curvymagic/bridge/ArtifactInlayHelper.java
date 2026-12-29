package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;

/**
 * Storage & eligibility helper for socketing a full 5-slot set of L2Artifacts (Head, Necklace,
 * Bracelet, Belt, Body — 1 per slot, stats only, no set effects) into weapons.
 */
public final class ArtifactInlayHelper {
    public static final int MAX_SOCKETS = 5;

    private static final TagKey<Item> TAG_MELEE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/melee_weapon"));
    private static final TagKey<Item> TAG_RANGED = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/ranged_weapon"));
    private static final TagKey<Item> TAG_SPEAR = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/spear"));
    private static final TagKey<Item> TAG_BOW = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/bow"));
    private static final TagKey<Item> TAG_CROSSBOW = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/crossbow"));

    private ArtifactInlayHelper() {}

    public static boolean isInlayableWeapon(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getMaxStackSize() > 1) return false;

        Item item = stack.getItem();
        if (item instanceof BlockItem
            || item instanceof ArmorItem
            || item instanceof PickaxeItem
            || item instanceof ShovelItem
            || item instanceof HoeItem
            || item instanceof ShearsItem
            || item instanceof FishingRodItem
            || item instanceof FlintAndSteelItem
            || item instanceof ShieldItem) {
            return false;
        }
        if (BackpackPlusHelper.isBackpack(stack)) return false;
        if (ModList.get().isLoaded("l2artifacts") && ArtifactInlayBridge.isArtifactItem(stack)) return false;

        // 1. Standard weapon subclasses
        if (item instanceof SwordItem
            || item instanceof AxeItem
            || item instanceof ProjectileWeaponItem
            || item instanceof TridentItem
            || item instanceof MaceItem) {
            return true;
        }

        // 2. Vanilla & NeoForge weapon / enchantable tags
        if (stack.is(ItemTags.SWORDS)
            || stack.is(ItemTags.AXES)
            || stack.is(ItemTags.WEAPON_ENCHANTABLE)
            || stack.is(ItemTags.SHARP_WEAPON_ENCHANTABLE)
            || stack.is(ItemTags.BOW_ENCHANTABLE)
            || stack.is(ItemTags.CROSSBOW_ENCHANTABLE)
            || stack.is(ItemTags.TRIDENT_ENCHANTABLE)
            || stack.is(ItemTags.MACE_ENCHANTABLE)
            || stack.is(TAG_MELEE)
            || stack.is(TAG_RANGED)
            || stack.is(TAG_SPEAR)
            || stack.is(TAG_BOW)
            || stack.is(TAG_CROSSBOW)) {
            return true;
        }

        // 3. Modded melee / spell weapons declaring positive ATTACK_DAMAGE in default attributes
        ItemAttributeModifiers defaults = item.getDefaultInstance().get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (defaults != null) {
            for (ItemAttributeModifiers.Entry entry : defaults.modifiers()) {
                EquipmentSlotGroup slot = entry.slot();
                if ((slot == EquipmentSlotGroup.MAINHAND || slot == EquipmentSlotGroup.HAND || slot == EquipmentSlotGroup.ANY)
                    && entry.attribute().equals(Attributes.ATTACK_DAMAGE)
                    && entry.modifier().amount() > 0.0) {
                    return true;
                }
            }
        }

        // 4. Dedicated magic casting weapons (staves, wands, scythes) that may not declare attack_damage
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        if (key != null) {
            String ns = key.getNamespace();
            String path = key.getPath();
            if (("goety".equals(ns) || "goety_cataclysm".equals(ns) || "goetyiron".equals(ns)
                    || "irons_spellbooks".equals(ns) || "cataclysm_spellbooks".equals(ns)
                    || "ars_nouveau".equals(ns) || "malum".equals(ns) || "malstone".equals(ns))
                && (path.contains("staff") || path.contains("wand") || path.contains("scythe") || path.contains("scepter"))) {
                return true;
            }
        }

        return false;
    }

    public static List<ItemStack> getSocketedArtifacts(@Nullable ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) return Collections.emptyList();
        ItemContainerContents contents = weapon.get(CurvyMagicMod.WEAPON_ARTIFACTS.get());
        if (contents == null || contents.getSlots() <= 0) return Collections.emptyList();
        List<ItemStack> out = new ArrayList<>(Math.min(MAX_SOCKETS, contents.getSlots()));
        int slots = contents.getSlots();
        for (int i = 0; i < slots && out.size() < MAX_SOCKETS; i++) {
            ItemStack s = contents.getStackInSlot(i);
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    public static int getSocketCount(@Nullable ItemStack weapon) {
        return getSocketedArtifacts(weapon).size();
    }

    public static boolean canSocketMore(@Nullable ItemStack weapon) {
        return isInlayableWeapon(weapon) && getSocketCount(weapon) < MAX_SOCKETS;
    }

    public static boolean canSocketArtifact(@Nullable ItemStack weapon, @Nullable ItemStack artifact) {
        if (!canSocketMore(weapon)) return false;
        if (!ModList.get().isLoaded("l2artifacts") || !ArtifactInlayBridge.isIdentifiedArtifact(artifact)) {
            return false;
        }
        int newSlot = ArtifactInlayBridge.getSlotOrdinal(artifact);
        if (newSlot < 0) return false;
        for (ItemStack existing : getSocketedArtifacts(weapon)) {
            if (ArtifactInlayBridge.getSlotOrdinal(existing) == newSlot) {
                return false;
            }
        }
        return true;
    }

    public static ItemStack withAddedArtifact(ItemStack weapon, ItemStack artifact) {
        if (!canSocketArtifact(weapon, artifact)) return ItemStack.EMPTY;
        ItemStack copy = weapon.copyWithCount(1);
        List<ItemStack> list = new ArrayList<>(getSocketedArtifacts(copy));
        list.add(artifact.copyWithCount(1));
        list.sort(Comparator.comparingInt(ArtifactInlayBridge::getSlotOrdinal));
        copy.set(CurvyMagicMod.WEAPON_ARTIFACTS.get(), ItemContainerContents.fromItems(list));
        return copy;
    }

    public static ItemStack getLastArtifact(@Nullable ItemStack weapon) {
        List<ItemStack> list = getSocketedArtifacts(weapon);
        if (list.isEmpty()) return ItemStack.EMPTY;
        return list.get(list.size() - 1).copyWithCount(1);
    }

    private static final ResourceLocation APOTH_SOCKETED_GEMS =
        ResourceLocation.fromNamespaceAndPath("apotheosis", "socketed_gems");

    public static boolean hasApotheosisGems(@Nullable ItemStack weapon) {
        if (weapon == null || weapon.isEmpty() || !ModList.get().isLoaded("apotheosis")) return false;
        try {
            DataComponentType<?> raw = BuiltInRegistries.DATA_COMPONENT_TYPE.get(APOTH_SOCKETED_GEMS);
            if (raw == null) return false;
            Object val = weapon.get(raw);
            if (val instanceof ItemContainerContents contents) {
                int slots = contents.getSlots();
                for (int i = 0; i < slots; i++) {
                    if (!contents.getStackInSlot(i).isEmpty()) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static ItemStack[] getSocketsBySlot(@Nullable ItemStack weapon) {
        ItemStack[] arr = new ItemStack[MAX_SOCKETS];
        for (int i = 0; i < MAX_SOCKETS; i++) arr[i] = ItemStack.EMPTY;
        if (weapon == null || weapon.isEmpty() || !ModList.get().isLoaded("l2artifacts")) return arr;
        for (ItemStack s : getSocketedArtifacts(weapon)) {
            int ord = ArtifactInlayBridge.getSlotOrdinal(s);
            if (ord >= 0 && ord < MAX_SOCKETS && arr[ord].isEmpty()) {
                arr[ord] = s;
            }
        }
        return arr;
    }

    public static ItemStack withAllArtifactsRemoved(ItemStack weapon) {
        ItemStack copy = weapon.copyWithCount(1);
        copy.remove(CurvyMagicMod.WEAPON_ARTIFACTS.get());
        return copy;
    }

    public static ItemStack withLastArtifactRemoved(ItemStack weapon) {
        ItemStack copy = weapon.copyWithCount(1);
        List<ItemStack> list = new ArrayList<>(getSocketedArtifacts(copy));
        if (list.isEmpty()) return copy;
        list.remove(list.size() - 1);
        if (list.isEmpty()) {
            copy.remove(CurvyMagicMod.WEAPON_ARTIFACTS.get());
        } else {
            copy.set(CurvyMagicMod.WEAPON_ARTIFACTS.get(), ItemContainerContents.fromItems(list));
        }
        return copy;
    }
}
