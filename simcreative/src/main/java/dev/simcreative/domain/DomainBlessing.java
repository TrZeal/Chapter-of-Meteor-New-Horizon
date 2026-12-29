package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/** Curated 3-pick-1 Astral Blessings offered between Endless Abyss floors. */
public enum DomainBlessing {
    MIGHT("might", "gui.simcreative.domain.blessing_might", "gui.simcreative.domain.blessing_might_desc"),
    IRONWALL("ironwall", "gui.simcreative.domain.blessing_ironwall", "gui.simcreative.domain.blessing_ironwall_desc"),
    SWIFTNESS("swiftness", "gui.simcreative.domain.blessing_swiftness", "gui.simcreative.domain.blessing_swiftness_desc"),
    VITALITY("vitality", "gui.simcreative.domain.blessing_vitality", "gui.simcreative.domain.blessing_vitality_desc"),
    AEGIS("aegis", "gui.simcreative.domain.blessing_aegis", "gui.simcreative.domain.blessing_aegis_desc"),
    HASTE("haste", "gui.simcreative.domain.blessing_haste", "gui.simcreative.domain.blessing_haste_desc"),
    FLAMEWARD("flameward", "gui.simcreative.domain.blessing_flameward", "gui.simcreative.domain.blessing_flameward_desc"),
    INSIGHT("insight", "gui.simcreative.domain.blessing_insight", "gui.simcreative.domain.blessing_insight_desc");

    private static final int LONG_DURATION = 20 * 60 * 10; // 10 minutes per pick, refreshed across floors
    public static final String PERSISTENT_EFFECTS_TAG = "simcreative_domain_effects";

    public final String id;
    public final String titleKey;
    public final String descKey;

    DomainBlessing(String id, String titleKey, String descKey) {
        this.id = id;
        this.titleKey = titleKey;
        this.descKey = descKey;
    }

    public static DomainBlessing byId(String id) {
        if (id == null) return null;
        for (DomainBlessing b : values()) {
            if (b.id.equals(id)) return b;
        }
        return null;
    }

    public static List<String> rollThreeIds(Random random) {
        List<DomainBlessing> pool = new ArrayList<>(List.of(values()));
        Collections.shuffle(pool, random);
        return List.of(pool.get(0).id, pool.get(1).id, pool.get(2).id);
    }

    public void apply(ServerPlayer player) {
        switch (this) {
            case MIGHT -> grantDomainEffect(player, new MobEffectInstance(MobEffects.DAMAGE_BOOST, LONG_DURATION, 1, true, true));
            case IRONWALL -> grantDomainEffect(player, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LONG_DURATION, 0, true, true));
            case SWIFTNESS -> {
                grantDomainEffect(player, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, LONG_DURATION, 1, true, true));
                grantDomainEffect(player, new MobEffectInstance(MobEffects.JUMP, LONG_DURATION, 0, true, true));
            }
            case VITALITY -> {
                player.setHealth(player.getMaxHealth());
                grantDomainEffect(player, new MobEffectInstance(MobEffects.REGENERATION, LONG_DURATION, 1, true, true));
            }
            case AEGIS -> {
                player.heal(player.getMaxHealth() * 0.5F);
                grantDomainEffect(player, new MobEffectInstance(MobEffects.ABSORPTION, LONG_DURATION, 3, true, true));
            }
            case HASTE -> {
                grantDomainEffect(player, new MobEffectInstance(MobEffects.DIG_SPEED, LONG_DURATION, 1, true, true));
                grantDomainEffect(player, new MobEffectInstance(MobEffects.DAMAGE_BOOST, LONG_DURATION, 0, true, true));
            }
            case FLAMEWARD -> {
                grantDomainEffect(player, new MobEffectInstance(MobEffects.FIRE_RESISTANCE, LONG_DURATION, 0, true, true));
                grantDomainEffect(player, new MobEffectInstance(MobEffects.SATURATION, 100, 0, true, false));
                grantDomainEffect(player, new MobEffectInstance(MobEffects.REGENERATION, LONG_DURATION, 0, true, true));
            }
            case INSIGHT -> {
                grantDomainEffect(player, new MobEffectInstance(MobEffects.NIGHT_VISION, LONG_DURATION, 0, true, false));
                grantDomainEffect(player, new MobEffectInstance(MobEffects.LUCK, LONG_DURATION, 1, true, true));
                grantDomainEffect(player, new MobEffectInstance(MobEffects.ABSORPTION, LONG_DURATION, 1, true, true));
            }
        }
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.25F);
        player.displayClientMessage(
                Component.translatable("message.simcreative.domain.blessing_applied", Component.translatable(titleKey))
                        .withStyle(ChatFormatting.GOLD),
                true);
    }

    /**
     * Applies a domain-scoped status effect (Endless Blessing or Leyline Disorder) and records its ID
     * in player persistent NBT so it is always stripped upon leaving, disconnecting, or relogging outside.
     */
    public static void grantDomainEffect(ServerPlayer player, MobEffectInstance effect) {
        if (player == null || effect == null) return;
        player.addEffect(effect);
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
        if (id == null) return;
        String idStr = id.toString();
        CompoundTag data = player.getPersistentData();
        ListTag list = data.getList(PERSISTENT_EFFECTS_TAG, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (idStr.equals(list.getString(i))) return;
        }
        list.add(StringTag.valueOf(idStr));
        data.put(PERSISTENT_EFFECTS_TAG, list);
    }

    /** Removes every domain-granted blessing/leyline effect tracked on this player. */
    public static void clearDomainEffects(ServerPlayer player) {
        if (player == null) return;
        CompoundTag data = player.getPersistentData();
        if (!data.contains(PERSISTENT_EFFECTS_TAG, Tag.TAG_LIST)) return;
        ListTag list = data.getList(PERSISTENT_EFFECTS_TAG, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation loc = ResourceLocation.tryParse(list.getString(i));
            if (loc == null) continue;
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(loc);
            holder.ifPresent(player::removeEffect);
        }
        data.remove(PERSISTENT_EFFECTS_TAG);
    }
}
