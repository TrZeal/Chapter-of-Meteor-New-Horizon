package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.block.JarredMobBlock;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.items.data.MobJarData;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Handles right-clicking live Bookwyrms / Occultism Spirits with an empty Ars Nouveau
 * Containment Jar ({@code ars_nouveau:mob_jar}) and transferring captured Spirits from
 * Occultism Soul Gems into placed empty Containment Jars.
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

    private static final Set<String> SOUL_GEM_IDS = Set.of(
        "occultism:soul_gem",
        "occultism:fragile_soul_gem"
    );

    private static boolean registered = false;

    private JarredMobEvents() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(JarredMobEvents::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(JarredMobEvents::onRightClickBlock);
    }

    public static boolean isBookwyrm(@Nullable Entity entity) {
        if (entity == null) return false;
        return ID_BOOKWYRM.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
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

    private static boolean isEmptyMobJarStack(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!ID_MOB_JAR.equals(id)) return false;
        try {
            MobJarData data = stack.get(DataComponentRegistry.MOB_JAR.get());
            if (data != null && data.entityTag().isPresent() && !data.entityTag().get().isEmpty()) {
                return false;
            }
        } catch (Throwable ignored) {
            // fallback: check vanilla ENTITY_DATA
        }
        CustomData ed = stack.get(DataComponents.ENTITY_DATA);
        return ed == null || ed.isEmpty();
    }

    private static void giveOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack held = event.getItemStack();
        Entity target = event.getTarget();
        if (player == null || level == null || target == null || !isEmptyMobJarStack(held)) return;

        boolean bookwyrm = isBookwyrm(target);
        boolean spirit = !bookwyrm && isControllerSpirit(target);
        if (!bookwyrm && !spirit) return;

        if (!level.isClientSide()) {
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            target.discard();
            ItemStack result = new ItemStack(bookwyrm
                ? CurvyMagicMod.JARRED_BOOKWYRM_ITEM.get()
                : CurvyMagicMod.JARRED_SPIRIT_ITEM.get());
            giveOrDrop(player, result);
            level.playSound(null, target.blockPosition(), SoundEvents.BOTTLE_FILL_DRAGONBREATH,
                SoundSource.PLAYERS, 0.9f, 1.15f);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        event.setCanceled(true);
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack held = event.getItemStack();
        if (player == null || level == null || held.isEmpty()) return;

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(held.getItem());
        if (itemId == null || !SOUL_GEM_IDS.contains(itemId.toString())) return;

        CustomData entityData = held.get(DataComponents.ENTITY_DATA);
        if (entityData == null || entityData.isEmpty()) return;
        CompoundTag tag = entityData.copyTag();
        String entityIdStr = tag.getString("id");
        ResourceLocation entityId = ResourceLocation.tryParse(entityIdStr);
        if (entityId == null) return;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).orElse(null);
        if (!isControllerSpiritType(type)) return;

        BlockPos pos = event.getPos();
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        if (!ID_MOB_JAR.equals(blockId)) return;
        BlockEntity be = level.getBlockEntity(pos);
        if (getArsMobJarEntity(be) != null) return;

        if (!level.isClientSide()) {
            level.setBlock(
                pos,
                CurvyMagicMod.JARRED_SPIRIT_BLOCK.get().defaultBlockState()
                    .setValue(JarredMobBlock.FACING, player.getDirection().getOpposite()),
                3
            );
            if (!player.getAbilities().instabuild) {
                if ("occultism:fragile_soul_gem".equals(itemId.toString())) {
                    held.shrink(1);
                } else {
                    held.remove(DataComponents.ENTITY_DATA);
                }
            }
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL_DRAGONBREATH,
                SoundSource.BLOCKS, 0.9f, 1.2f);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        event.setCanceled(true);
    }
}
