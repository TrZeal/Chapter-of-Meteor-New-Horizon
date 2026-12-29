package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.hollingsworth.arsnouveau.client.particle.ParticleUtil;
import com.hollingsworth.arsnouveau.common.block.tile.AlchemicalSourcelinkTile;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Fallback Source generation and manual berry-feeding support for Ars Nouveau's
 * {@link AlchemicalSourcelinkTile}:
 * <ol>
 *   <li>Consumes 100 mB potion fluids from any nearby {@link IFluidHandler} block
 *       (Create fluid tanks, Mekanism tanks, MBD2 hatches, etc.) using the vanilla
 *       alchemical formula, with a 1.8x bonus for Botania brew fluids.</li>
 *   <li>Falls back to consuming 1 {@code ars_nouveau:sourceberry_bush} from nearby
 *       {@link IItemHandler} blocks for 15 Source (early-game trickle).</li>
 *   <li>Allows players to right-click the Alchemical Sourcelink with a Sourceberry
 *       to feed 1 berry directly for 15 Source.</li>
 * </ol>
 */
public final class AlchemicalSourcelinkHelper {
    private static final int POTION_DRAIN_MB = 100;
    private static final int SOURCEBERRY_SOURCE = 15;
    private static final int LIFE_ESSENCE_SOURCE = 220;
    private static final int ANTILIFE_SOURCE = 360;
    private static final int ANIMATED_SPIRITUS_SOURCE = 420;
    private static final double BOTANIA_BREW_MULTIPLIER = 1.8;
    private static final double BLOOD_ELIXIR_MULTIPLIER = 2.4;
    private static final String BOTANIA_BREW_FLAG = "cmnh_botania_brew";
    private static final String BLOOD_ELIXIR_FLAG = "cmnh_blood_elixir";
    private static final ResourceLocation SOURCEBERRY_ID =
        ResourceLocation.fromNamespaceAndPath("ars_nouveau", "sourceberry_bush");
    private static final ResourceLocation LIFE_ESSENCE_FLUID_ID =
        ResourceLocation.fromNamespaceAndPath("neovitae", "essentia_vitae_source");
    private static final ResourceLocation ANIMATED_SPIRITUS_FLUID_ID =
        ResourceLocation.fromNamespaceAndPath("neovitae", "animated_spiritus_source");
    private static final ResourceLocation ANTILIFE_FLUID_ID =
        ResourceLocation.fromNamespaceAndPath("animusnv", "antilife");
    private static final ResourceLocation ANTILIFE_SOURCE_FLUID_ID =
        ResourceLocation.fromNamespaceAndPath("animusnv", "antilife_source");

    private static volatile Item cachedSourceberry;
    private static volatile boolean sourceberryLookedUp;

    private AlchemicalSourcelinkHelper() {}

    public static void registerEvents() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            PlayerInteractEvent.RightClickBlock.class,
            AlchemicalSourcelinkHelper::onRightClickBlock
        );
    }

    @Nullable
    private static Item getSourceberryItem() {
        if (!sourceberryLookedUp) {
            cachedSourceberry = BuiltInRegistries.ITEM.getOptional(SOURCEBERRY_ID).orElse(null);
            sourceberryLookedUp = true;
        }
        return cachedSourceberry;
    }

    public static void tryGenerateFromFallback(AlchemicalSourcelinkTile tile, ServerLevel level) {
        try {
            if (tryConsumeNearbyPotionFluid(tile, level)) {
                return;
            }
            tryConsumeNearbySourceberry(tile, level);
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error(
                "Error in AlchemicalSourcelink fallback generation at {}",
                tile.getBlockPos(),
                t
            );
        }
    }

    private static boolean tryConsumeNearbyPotionFluid(AlchemicalSourcelinkTile tile, ServerLevel level) {
        BlockPos origin = tile.getBlockPos();
        Set<BlockPos> candidates = collectFluidCandidates(origin);
        boolean botaniaLoaded = ModList.get().isLoaded("botania");

        for (BlockPos pos : candidates) {
            if (!level.isLoaded(pos)) continue;
            IFluidHandler handler = findFluidHandler(level, pos, origin);
            if (handler == null) continue;

            int tanks = handler.getTanks();
            for (int tank = 0; tank < tanks; tank++) {
                FluidStack fluid = handler.getFluidInTank(tank);
                if (fluid.isEmpty() || fluid.getAmount() < POTION_DRAIN_MB) continue;
                if (CurvyMagicMod.isMagicFluid(fluid)) continue;

                int source = computePotionFluidSource(fluid, botaniaLoaded);
                if (source <= 0) continue;
                if (!(tile.canAcceptSource(source) || tile.getSource() <= 0)) continue;

                FluidStack toDrain = fluid.copyWithAmount(POTION_DRAIN_MB);
                FluidStack simulated = handler.drain(toDrain, IFluidHandler.FluidAction.SIMULATE);
                if (simulated.isEmpty() || simulated.getAmount() < POTION_DRAIN_MB) continue;

                FluidStack drained = handler.drain(toDrain, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty() && drained.getAmount() >= POTION_DRAIN_MB) {
                    tile.addSource(source);
                    spawnTransferVisual(level, pos, origin, tile);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean tryConsumeNearbySourceberry(AlchemicalSourcelinkTile tile, ServerLevel level) {
        if (!(tile.canAcceptSource(SOURCEBERRY_SOURCE) || tile.getSource() <= 0)) {
            return false;
        }
        Item berryItem = getSourceberryItem();
        if (berryItem == null) return false;

        BlockPos origin = tile.getBlockPos();
        Set<BlockPos> candidates = collectItemCandidates(origin);

        for (BlockPos pos : candidates) {
            if (!level.isLoaded(pos)) continue;
            IItemHandler handler = findItemHandler(level, pos, origin);
            if (handler == null) continue;

            int slots = handler.getSlots();
            for (int slot = 0; slot < slots; slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (stack.isEmpty() || !stack.is(berryItem)) continue;

                ItemStack simulated = handler.extractItem(slot, 1, true);
                if (simulated.isEmpty() || !simulated.is(berryItem) || simulated.getCount() < 1) continue;

                ItemStack extracted = handler.extractItem(slot, 1, false);
                if (!extracted.isEmpty() && extracted.is(berryItem) && extracted.getCount() >= 1) {
                    tile.addSource(SOURCEBERRY_SOURCE);
                    spawnTransferVisual(level, pos, origin, tile);
                    return true;
                }
            }
        }
        return false;
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        try {
            Item berryItem = getSourceberryItem();
            if (berryItem == null) return;

            ItemStack held = event.getItemStack();
            if (held.isEmpty() || !held.is(berryItem)) return;

            Level level = event.getLevel();
            BlockPos pos = event.getPos();
            if (!(level.getBlockEntity(pos) instanceof AlchemicalSourcelinkTile tile)) {
                return;
            }

            // Always prevent placing a sourceberry bush on the side of the sourcelink.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));

            if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
                return;
            }

            Player player = event.getEntity();
            boolean canAccept = tile.canAcceptSource()
                && (tile.canAcceptSource(SOURCEBERRY_SOURCE) || tile.getSource() <= 0);
            if (!canAccept) {
                player.displayClientMessage(
                    Component.translatable(
                        "curvy_magic.message.alchemical_full",
                        tile.getSource(),
                        tile.getMaxSource()
                    ),
                    true
                );
                return;
            }

            ItemStack particleStack = held.copyWithCount(1);
            tile.addSource(SOURCEBERRY_SOURCE);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }

            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 0.85;
            double cz = pos.getZ() + 0.5;
            serverLevel.sendParticles(
                new ItemParticleOption(ParticleTypes.ITEM, particleStack),
                cx, cy, cz, 8, 0.18, 0.15, 0.18, 0.04
            );
            serverLevel.sendParticles(
                ParticleTypes.WITCH,
                cx, cy + 0.1, cz, 6, 0.2, 0.2, 0.2, 0.02
            );
            serverLevel.playSound(null, pos, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 0.55F, 1.15F);
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.45F, 1.3F);

            player.displayClientMessage(
                Component.translatable(
                    "curvy_magic.message.alchemical_berry_fed",
                    SOURCEBERRY_SOURCE,
                    tile.getSource(),
                    tile.getMaxSource()
                ),
                true
            );
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Error handling Sourceberry feeding on Alchemical Sourcelink", t);
        }
    }

    private static Set<BlockPos> collectFluidCandidates(BlockPos origin) {
        Set<BlockPos> positions = new LinkedHashSet<>();
        for (BlockPos p : BlockPos.withinManhattan(origin.below(1), 1, 1, 1)) {
            if (!p.equals(origin)) {
                positions.add(p.immutable());
            }
        }
        for (Direction dir : Direction.values()) {
            positions.add(origin.relative(dir));
        }
        return positions;
    }

    private static Set<BlockPos> collectItemCandidates(BlockPos origin) {
        Set<BlockPos> positions = new LinkedHashSet<>();
        for (Direction dir : Direction.values()) {
            positions.add(origin.relative(dir));
        }
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-1, -3, -1), origin.offset(1, -1, 1))) {
            if (!p.equals(origin)) {
                positions.add(p.immutable());
            }
        }
        for (BlockPos p : BlockPos.withinManhattan(origin.below(1), 1, 1, 1)) {
            if (!p.equals(origin)) {
                positions.add(p.immutable());
            }
        }
        return positions;
    }

    @Nullable
    private static IFluidHandler findFluidHandler(ServerLevel level, BlockPos pos, BlockPos origin) {
        Direction preferred = directionToward(pos, origin);
        if (preferred != null) {
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, preferred);
            if (handler != null) return handler;
        }
        IFluidHandler nullSide = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (nullSide != null) return nullSide;
        for (Direction dir : Direction.values()) {
            if (dir == preferred) continue;
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, dir);
            if (handler != null) return handler;
        }
        return null;
    }

    @Nullable
    private static IItemHandler findItemHandler(ServerLevel level, BlockPos pos, BlockPos origin) {
        Direction preferred = directionToward(pos, origin);
        if (preferred != null) {
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, preferred);
            if (handler != null) return handler;
        }
        IItemHandler nullSide = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (nullSide != null) return nullSide;
        for (Direction dir : Direction.values()) {
            if (dir == preferred) continue;
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, dir);
            if (handler != null) return handler;
        }
        return null;
    }

    @Nullable
    private static Direction directionToward(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX();
        int dy = to.getY() - from.getY();
        int dz = to.getZ() - from.getZ();
        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1) {
            return Direction.fromDelta(dx, dy, dz);
        }
        return Direction.UP;
    }

    private static int computePotionFluidSource(FluidStack fluid, boolean botaniaLoaded) {
        // Case A: Standard potion fluids & Create potion fluids carrying POTION_CONTENTS
        PotionContents potionContents = fluid.get(DataComponents.POTION_CONTENTS);
        if (potionContents != null && hasPotionData(potionContents)) {
            int source = computeAlchemicalFormula(potionContents.getAllEffects());
            if (hasCustomFlag(fluid, BLOOD_ELIXIR_FLAG)) {
                source = multiplyWithClamp(source, BLOOD_ELIXIR_MULTIPLIER);
            } else if (hasCustomFlag(fluid, BOTANIA_BREW_FLAG)) {
                source = multiplyWithClamp(source, BOTANIA_BREW_MULTIPLIER);
            }
            return source;
        }

        // Case B: Any fluid directly carrying a Botania Brew data component
        if (botaniaLoaded) {
            List<MobEffectInstance> brewEffects = BotaniaBrewHelper.extractBrewEffects(fluid);
            if (brewEffects != null) {
                int source = computeAlchemicalFormula(brewEffects);
                return multiplyWithClamp(source, BOTANIA_BREW_MULTIPLIER);
            }
        }

        // Case C: Blood Magic (Neo Vitae / Animus) Life Essence, Antilife & Animated Spiritus fluids
        ResourceLocation fluidId = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
        if (LIFE_ESSENCE_FLUID_ID.equals(fluidId)) {
            return LIFE_ESSENCE_SOURCE;
        }
        if (ANIMATED_SPIRITUS_FLUID_ID.equals(fluidId)) {
            return ANIMATED_SPIRITUS_SOURCE;
        }
        if (ANTILIFE_FLUID_ID.equals(fluidId) || ANTILIFE_SOURCE_FLUID_ID.equals(fluidId)) {
            return ANTILIFE_SOURCE;
        }
        return 0;
    }

    private static boolean hasPotionData(PotionContents contents) {
        return contents.potion().isPresent() || !contents.customEffects().isEmpty();
    }

    private static boolean hasCustomFlag(FluidStack fluid, String flagKey) {
        CustomData customData = fluid.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            return false;
        }
        CompoundTag tag = customData.copyTag();
        return tag.getBoolean(flagKey);
    }

    private static int computeAlchemicalFormula(Iterable<MobEffectInstance> effects) {
        long source = 75L;
        Set<MobEffect> effectTypes = new HashSet<>();
        for (MobEffectInstance e : effects) {
            if (e == null) continue;
            source += (e.getDuration() / 50L);
            source += (long) e.getAmplifier() * 250L;
            source += 150L;
            if (e.getEffect() != null) {
                effectTypes.add(e.getEffect().value());
            }
        }
        if (effectTypes.size() > 1) {
            double scaled = source * Math.pow(2.1, effectTypes.size());
            if (scaled >= Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
            return (int) scaled;
        }
        return source >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) source;
    }

    private static int multiplyWithClamp(int value, double factor) {
        if (value <= 0) return 0;
        double scaled = Math.round(value * factor);
        if (scaled >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        return Math.max(1, (int) scaled);
    }

    private static void spawnTransferVisual(
        ServerLevel level,
        BlockPos fromPos,
        BlockPos toPos,
        AlchemicalSourcelinkTile tile
    ) {
        try {
            ParticleUtil.spawnFollowProjectile(level, fromPos, toPos, tile.getColor());
        } catch (Throwable ignored) {
            level.sendParticles(
                ParticleTypes.WITCH,
                toPos.getX() + 0.5,
                toPos.getY() + 0.85,
                toPos.getZ() + 0.5,
                4,
                0.15,
                0.15,
                0.15,
                0.02
            );
        }
    }
}
