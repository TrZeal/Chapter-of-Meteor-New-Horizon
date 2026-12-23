package dev.simcreative;

import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Applies the live ability permissions granted by drives. Grants disappear as soon as their drive/card is gone. */
public final class AbilityEngine {
    private record SavedFlight(boolean mayfly, boolean flying) { }
    private static final Map<UUID, SavedFlight> SAVED_FLIGHT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> REVIVAL_READY_AT = new ConcurrentHashMap<>();
    /** Players who currently hold the insight night-vision grant (so we can remove only our own effect). */
    private static final Set<UUID> INSIGHT_ACTIVE = ConcurrentHashMap.newKeySet();
    /** Five minutes between fatal-damage rescues. */
    public static final long REVIVAL_COOLDOWN_TICKS = 6_000L;
    /** Radius of the insight mob outline and refresh intervals in ticks. */
    public static final double INSIGHT_RADIUS = 32.0D;

    private AbilityEngine() { }

    public static void tick(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            // Real creative/spectator already has everything. Do not overwrite that flight state.
            restore(player);
            return;
        }
        if (!player.isAlive()) {
            restore(player);
            return;
        }
        Set<String> abilities = AuthorityService.permissions(player).abilities();
        applyFlight(player, abilities.contains("flight"));
        applyInsight(player, abilities.contains("insight"));
        applyVoidstep(player, abilities.contains("voidstep"));
        if (abilities.contains("satiety")) {
            var food = player.getFoodData();
            if (food.getFoodLevel() != 20) food.setFoodLevel(20);
            if (food.getSaturationLevel() < 20.0F) food.setSaturation(20.0F);
            if (food.getExhaustionLevel() > 0.0F) food.setExhaustion(0.0F);
        }
        if (abilities.contains("armament")) repairGear(player);
        if (abilities.contains("purity")) cleanse(player);
        if (abilities.contains("revival")) {
            long now = player.level().getGameTime();
            Long readyAt = REVIVAL_READY_AT.get(player.getUUID());
            if (readyAt != null && now >= readyAt) REVIVAL_READY_AT.remove(player.getUUID());
            if (player.getHealth() < player.getMaxHealth() && player.tickCount % 20 == 0) {
                player.heal(Math.min(2.0F, player.getMaxHealth() - player.getHealth()));
            }
        } else {
            REVIVAL_READY_AT.remove(player.getUUID());
        }
    }

    private static void repairGear(ServerPlayer player) {
        var inventory = player.getInventory();
        repairStacks(inventory.items);
        repairStacks(inventory.armor);
        repairStacks(inventory.offhand);
    }

    private static void repairStacks(List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.getDamageValue() > 0) {
                stack.setDamageValue(0);
            }
        }
    }

    private static void cleanse(ServerPlayer player) {
        if (player.getRemainingFireTicks() > 0) player.clearFire();
        if (player.getAirSupply() < player.getMaxAirSupply()) player.setAirSupply(player.getMaxAirSupply());
        if (player.getTicksFrozen() > 0) player.setTicksFrozen(0);
        List<Holder<MobEffect>> harmful = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                harmful.add(effect.getEffect());
            }
        }
        for (Holder<MobEffect> effect : harmful) player.removeEffect(effect);
    }

    private static void applyFlight(ServerPlayer player, boolean enabled) {
        Abilities abilities = player.getAbilities();
        UUID id = player.getUUID();
        if (enabled) {
            SAVED_FLIGHT.computeIfAbsent(id, ignored -> new SavedFlight(abilities.mayfly, abilities.flying));
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                player.onUpdateAbilities();
            }
        } else {
            SavedFlight saved = SAVED_FLIGHT.remove(id);
            if (saved != null) restoreFlight(player, saved);
        }
    }

    /** Night vision for the holder plus the vanilla glowing outline on nearby living entities. */
    private static void applyInsight(ServerPlayer player, boolean enabled) {
        UUID id = player.getUUID();
        if (!enabled) {
            if (INSIGHT_ACTIVE.remove(id)) {
                MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
                if (current != null && current.isAmbient() && !current.showIcon()) {
                    player.removeEffect(MobEffects.NIGHT_VISION);
                }
            }
            return;
        }
        if (player.tickCount % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        }
        INSIGHT_ACTIVE.add(id);
        if (player.tickCount % 10 == 0) {
            for (LivingEntity nearby : player.level().getEntitiesOfClass(
                    LivingEntity.class, player.getBoundingBox().inflate(INSIGHT_RADIUS),
                    entity -> entity != player && entity.isAlive())) {
                nearby.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
            }
        }
    }

    /**
     * Walk on the top of water/lava. The client predicts fluid movement, so the
     * server snaps the player's feet to the liquid surface whenever gravity pulls
     * them just below it. Sneaking intentionally lets the player sink/swim down.
     */
    private static void applyVoidstep(ServerPlayer player, boolean enabled) {
        if (!enabled || player.isPassenger() || player.isCrouching()) return;
        var level = player.level();
        BlockPos pos = BlockPos.containing(player.getX(), player.getY() - 0.1D, player.getZ());
        FluidState fluid = level.getFluidState(pos);
        if (fluid.isEmpty()) {
            pos = pos.below();
            fluid = level.getFluidState(pos);
            if (fluid.isEmpty()) return;
        }
        double surface = pos.getY() + fluid.getHeight(level, pos);
        double feet = player.getY();
        double gap = surface - feet;
        // A small gap is normal walking bounce. A large gap is only caught while
        // falling in from above; a submerged player remains free to swim upward.
        if (gap <= 0.001D || !(gap <= 0.6D || player.fallDistance > 0.25F)) return;
        player.teleportTo(player.getX(), surface, player.getZ());
        player.setDeltaMovement(player.getDeltaMovement().x, Math.max(0.0D, player.getDeltaMovement().y),
                player.getDeltaMovement().z);
        player.resetFallDistance();
        player.setOnGround(true);
    }

    private static void restoreFlight(ServerPlayer player, SavedFlight saved) {
        Abilities abilities = player.getAbilities();
        boolean mayfly = saved.mayfly;
        if (abilities.mayfly != mayfly || abilities.flying != saved.flying) {
            abilities.mayfly = mayfly;
            abilities.flying = saved.flying;
            player.onUpdateAbilities();
        }
    }

    /** Revoke the flight grant. Food, healing, repairs and immunities are evaluated live and need no restoration. */
    public static void restore(ServerPlayer player) {
        SavedFlight saved = SAVED_FLIGHT.remove(player.getUUID());
        if (saved != null) restoreFlight(player, saved);
        if (INSIGHT_ACTIVE.remove(player.getUUID())) {
            MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
            if (current != null && current.isAmbient() && !current.showIcon()) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
        }
    }

    public static void forget(ServerPlayer player) {
        restore(player);
        REVIVAL_READY_AT.remove(player.getUUID());
    }

    public static void restoreAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) forget(player);
        REVIVAL_READY_AT.clear();
    }

    private static boolean has(ServerPlayer player, String ability) {
        return AuthorityService.permissions(player).abilities().contains(ability);
    }

    private static boolean isEnvironmental(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FREEZING)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH)
                || source.is(DamageTypes.HOT_FLOOR) || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.STALAGMITE)
                || source.is(DamageTypes.DRY_OUT) || source.is(DamageTypes.OUTSIDE_BORDER)
                || source.is(DamageTypes.FLY_INTO_WALL);
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        Set<String> abilities = AuthorityService.permissions(player).abilities();
        DamageSource source = event.getSource();
        if (abilities.contains("invulnerable") && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            return;
        }
        if (abilities.contains("voidstep") && source.is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
            return;
        }
        if (abilities.contains("satiety") && source.is(DamageTypes.STARVE)) {
            event.setCanceled(true);
            player.getFoodData().setFoodLevel(20);
            return;
        }
        if (abilities.contains("purity") && isEnvironmental(source)) {
            event.setCanceled(true);
            cleanse(player);
            return;
        }
        if (abilities.contains("revival") && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && event.getAmount() >= player.getHealth() + player.getAbsorptionAmount()) {
            UUID id = player.getUUID();
            long now = player.level().getGameTime();
            Long readyAt = REVIVAL_READY_AT.get(id);
            if (readyAt == null || now >= readyAt) {
                event.setCanceled(true);
                player.setHealth(player.getMaxHealth());
                cleanse(player);
                REVIVAL_READY_AT.put(id, now + REVIVAL_COOLDOWN_TICKS);
                player.displayClientMessage(Component.translatable("message.simcreative.revival_triggered"), true);
            }
        }
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        if (!has(player, "instant_mine")) return;
        if (player.gameMode.destroyBlock(event.getPos())) event.setCanceled(true);
    }

    private static void giveBack(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    public static void onArrowLoose(ArrowLooseEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator() || !event.hasAmmo() || !has(player, "armament")) return;
        boolean infinity = event.getBow().getEnchantments().keySet().stream()
                .anyMatch(ench -> ench.is(Enchantments.INFINITY));
        if (!infinity) giveBack(player, new ItemStack(Items.ARROW));
    }

    public static void onUseItemStop(LivingEntityUseItemEvent.Stop event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        ItemStack used = event.getItem();
        if (!(used.getItem() instanceof CrossbowItem) || !has(player, "armament")) return;
        ChargedProjectiles charged = used.get(DataComponents.CHARGED_PROJECTILES);
        if (charged == null || charged.isEmpty()) return;
        for (ItemStack projectile : charged.getItems()) {
            giveBack(player, new ItemStack(projectile.getItem(), 1));
        }
    }

    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) return;
        if (!(event.getEntity() instanceof ThrownTrident trident)) return;
        if (!(trident.getOwner() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator() || !has(player, "armament")) return;
        event.setCanceled(true);
        giveBack(player, new ItemStack(Items.TRIDENT));
    }
}
