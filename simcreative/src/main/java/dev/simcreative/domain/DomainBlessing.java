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
    public static final String PERSISTENT_EFFECT_ENTRIES_TAG = "simcreative_domain_effect_entries";
    public static final String SPEC_INVIS_TAG = "simcreative_domain_spec_invis";
    public static final String SPEC_ABILITIES_TAG = "simcreative_domain_spec_abilities";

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
     * Applies a domain-scoped status effect (Endless Blessing or Leyline Disorder) while preserving any
     * pre-existing native/external potion or curio effect of the same type:
     * - Records ONLY when player.addEffect(effect) actually returns true.
     * - Records both the domain grant's expiry timestamp (grantExpireAt) and any overridden external
     *   effect's real expiry timestamp (prevExpireAt = now + origDuration).
     * - On clearDomainEffects, never removes an effect that was later replaced by a stronger/newer external
     *   potion, and restores an overridden external effect ONLY for its remaining unexpired duration.
     */
    public static void grantDomainEffect(ServerPlayer player, MobEffectInstance effect) {
        if (player == null || effect == null) return;
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
        if (id == null) return;
        String idStr = id.toString();
        long now = player.level().getGameTime();
        long grantExpireAt = effect.isInfiniteDuration() ? -1L : (now + effect.getDuration());

        CompoundTag data = player.getPersistentData();
        ListTag entries = data.getList(PERSISTENT_EFFECT_ENTRIES_TAG, Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag rec = entries.getCompound(i);
            if (idStr.equals(rec.getString("id"))) {
                if (player.addEffect(effect)) {
                    rec.putInt("grantAmp", effect.getAmplifier());
                    rec.putLong("grantExpireAt", grantExpireAt);
                    data.put(PERSISTENT_EFFECT_ENTRIES_TAG, entries);
                }
                return;
            }
        }

        MobEffectInstance existing = player.getEffect(effect.getEffect());
        if (existing == null) {
            if (!player.addEffect(effect)) return;
            CompoundTag rec = new CompoundTag();
            rec.putString("id", idStr);
            rec.putInt("grantAmp", effect.getAmplifier());
            rec.putLong("grantExpireAt", grantExpireAt);
            rec.putBoolean("hadPrev", false);
            entries.add(rec);
            data.put(PERSISTENT_EFFECT_ENTRIES_TAG, entries);
            return;
        }

        // Player already has a native/external effect: only override if domain effect is strictly stronger
        boolean domainStronger = effect.getAmplifier() > existing.getAmplifier()
                || (effect.getAmplifier() == existing.getAmplifier()
                && !existing.isInfiniteDuration()
                && effect.getDuration() > existing.getDuration());
        if (!domainStronger) {
            return;
        }

        int prevAmp = existing.getAmplifier();
        boolean prevInf = existing.isInfiniteDuration();
        long prevExpireAt = prevInf ? -1L : (now + existing.getDuration());
        boolean prevAmb = existing.isAmbient();
        boolean prevVis = existing.isVisible();
        boolean prevIcon = existing.showIcon();

        if (!player.addEffect(effect)) return;

        CompoundTag rec = new CompoundTag();
        rec.putString("id", idStr);
        rec.putInt("grantAmp", effect.getAmplifier());
        rec.putLong("grantExpireAt", grantExpireAt);
        rec.putBoolean("hadPrev", true);
        rec.putInt("prevAmp", prevAmp);
        rec.putBoolean("prevInf", prevInf);
        rec.putLong("prevExpireAt", prevExpireAt);
        rec.putBoolean("prevAmb", prevAmb);
        rec.putBoolean("prevVis", prevVis);
        rec.putBoolean("prevIcon", prevIcon);
        entries.add(rec);
        data.put(PERSISTENT_EFFECT_ENTRIES_TAG, entries);
    }

    /** Removes only domain-granted effects still owned by this system and restores unexpired external effects. */
    public static void clearDomainEffects(ServerPlayer player) {
        if (player == null) return;
        CompoundTag data = player.getPersistentData();
        long now = player.level().getGameTime();
        if (data.contains(PERSISTENT_EFFECT_ENTRIES_TAG, Tag.TAG_LIST)) {
            ListTag entries = data.getList(PERSISTENT_EFFECT_ENTRIES_TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag rec = entries.getCompound(i);
                ResourceLocation loc = ResourceLocation.tryParse(rec.getString("id"));
                if (loc == null) continue;
                Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(loc);
                if (holder.isEmpty()) continue;

                MobEffectInstance cur = player.getEffect(holder.get());
                if (cur == null) {
                    // Domain effect already expired or was cleared externally; do NOT resurrect old external potions
                    continue;
                }
                int grantAmp = rec.getInt("grantAmp");
                long grantExpireAt = rec.getLong("grantExpireAt");
                boolean stillDomainOwned;
                if (cur.getAmplifier() != grantAmp) {
                    stillDomainOwned = false;
                } else if (grantExpireAt < 0L) {
                    stillDomainOwned = cur.isInfiniteDuration();
                } else {
                    stillDomainOwned = !cur.isInfiniteDuration()
                            && Math.abs((now + cur.getDuration()) - grantExpireAt) <= 40L;
                }
                if (!stillDomainOwned) {
                    // Current effect does not match our grant (e.g. cleared and replaced by a shorter/weaker external potion)
                    continue;
                }
                player.removeEffect(holder.get());
                if (rec.getBoolean("hadPrev")) {
                    if (rec.getBoolean("prevInf")) {
                        player.addEffect(new MobEffectInstance(
                                holder.get(), MobEffectInstance.INFINITE_DURATION,
                                Math.max(0, rec.getInt("prevAmp")),
                                rec.getBoolean("prevAmb"), rec.getBoolean("prevVis"), rec.getBoolean("prevIcon")));
                    } else {
                        long remaining = rec.getLong("prevExpireAt") - now;
                        if (remaining > 0L) {
                            int dur = (int) Math.min(Integer.MAX_VALUE, remaining);
                            player.addEffect(new MobEffectInstance(
                                    holder.get(), dur, Math.max(0, rec.getInt("prevAmp")),
                                    rec.getBoolean("prevAmb"), rec.getBoolean("prevVis"), rec.getBoolean("prevIcon")));
                        }
                    }
                }
            }
            data.remove(PERSISTENT_EFFECT_ENTRIES_TAG);
        }
        // Backwards compatibility: clean up legacy string-list tag if present from older saves
        if (data.contains(PERSISTENT_EFFECTS_TAG, Tag.TAG_LIST)) {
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
}
