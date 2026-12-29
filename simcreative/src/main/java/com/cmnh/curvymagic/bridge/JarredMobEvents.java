package com.cmnh.curvymagic.bridge;

import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Inspects native Ars Nouveau Containment Jars ({@code ars_nouveau:mob_jar} / {@link MobJarTile})
 * so the Arcane ME Controller ({@code SpiritCensusMixin}) recognizes jarred Occultism spirits and
 * the Twin Nailong Controllers ({@code NailongControllerManager}) recognize jarred Bookwyrms.
 */
public final class JarredMobEvents {
    public static final ResourceLocation ID_BOOKWYRM =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "bookwyrm");
    public static final ResourceLocation ID_MOB_JAR =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "mob_jar");
    public static final TagKey<EntityType<?>> TAG_CONTROLLER_SPIRITS =
        TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("arcanegrid", "controller_spirits"));

    private static final Set<String> FALLBACK_SPIRIT_IDS = Set.of(
        "occultism:foliot",
        "occultism:djinni",
        "occultism:afrit",
        "occultism:marid"
    );

    private JarredMobEvents() {}

    /**
     * Kept as a no-op entry point; mob containment is handled natively by Ars Nouveau's
     * Ritual of Containment and Containment Jar ({@code ars_nouveau:mob_jar}).
     */
    public static void registerEvents() {}

    public static boolean isBookwyrmType(@Nullable EntityType<?> type) {
        if (type == null) return false;
        return ID_BOOKWYRM.equals(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    public static boolean isBookwyrm(@Nullable Entity entity) {
        return entity != null && isBookwyrmType(entity.getType());
    }

    public static boolean isControllerSpiritType(@Nullable EntityType<?> type) {
        if (type == null) return false;
        if (type.is(TAG_CONTROLLER_SPIRITS)) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id != null && FALLBACK_SPIRIT_IDS.contains(id.toString());
    }

    public static boolean isControllerSpirit(@Nullable Entity entity) {
        return entity != null && isControllerSpiritType(entity.getType());
    }

    @Nullable
    public static Entity getArsMobJarEntity(@Nullable BlockEntity be) {
        if (be == null) return null;
        try {
            if (be instanceof MobJarTile jarTile) {
                return jarTile.getEntity();
            }
        } catch (Throwable ignored) {
            // Ars Nouveau absent or transient
        }
        return null;
    }

    /**
     * Resolves the {@link EntityType} stored inside a native Ars Nouveau {@link MobJarTile},
     * checking both {@link MobJarTile#getEntity()} and serialized {@code entityTag.id} fallback
     * so chunk reloads on dedicated/integrated servers always detect contained mobs reliably.
     */
    @Nullable
    public static EntityType<?> getArsMobJarEntityType(@Nullable BlockEntity be) {
        if (be == null) return null;
        try {
            if (be instanceof MobJarTile jarTile) {
                Entity entity = jarTile.getEntity();
                if (entity != null) {
                    return entity.getType();
                }
                Level level = be.getLevel();
                if (level != null) {
                    CompoundTag saved = jarTile.saveWithoutMetadata(level.registryAccess());
                    if (saved.contains("entityTag", Tag.TAG_COMPOUND)) {
                        String idStr = saved.getCompound("entityTag").getString("id");
                        ResourceLocation loc = ResourceLocation.tryParse(idStr);
                        if (loc != null) {
                            return BuiltInRegistries.ENTITY_TYPE.getOptional(loc).orElse(null);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Ars Nouveau absent or transient
        }
        return null;
    }
}
