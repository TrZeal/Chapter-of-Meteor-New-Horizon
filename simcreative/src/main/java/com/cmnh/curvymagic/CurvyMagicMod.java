package com.cmnh.curvymagic;

import com.cmnh.curvymagic.ascension.AscensionCommand;
import com.cmnh.curvymagic.ascension.AscensionFlightService;
import com.cmnh.curvymagic.ascension.AscensionItems;
import com.cmnh.curvymagic.ascension.AscensionStationService;
import com.cmnh.curvymagic.ascension.DimensionGateGuard;
import com.cmnh.curvymagic.block.AstralRiftCurtainBlock;
import com.cmnh.curvymagic.block.AstralRiftManager;
import com.cmnh.curvymagic.block.JarredMobBlock;
import com.cmnh.curvymagic.block.JarredMobBlockEntity;
import com.cmnh.curvymagic.block.TallJarredMobBlock;
import com.cmnh.curvymagic.block.WanjiPortalAnchorBlock;
import com.cmnh.curvymagic.block.WanjiPortalAnchorBlockEntity;
import com.cmnh.curvymagic.block.WanjiPortalCurtainBlock;
import com.cmnh.curvymagic.bridge.AlchemicalSourcelinkHelper;
import com.cmnh.curvymagic.bridge.ArtifactInlayEvents;
import com.cmnh.curvymagic.bridge.ArtifactInlayExtractRecipe;
import com.cmnh.curvymagic.bridge.ArtifactInlaySmithingRecipe;
import com.cmnh.curvymagic.bridge.ArtifactWithdrawalSmithingRecipe;
import com.cmnh.curvymagic.bridge.BackpackPlusEvents;
import com.cmnh.curvymagic.bridge.BackpackPlusSmithingRecipe;
import com.cmnh.curvymagic.bridge.FluidHatchBarHandler;
import com.cmnh.curvymagic.bridge.GreenhousePlantingManager;
import com.cmnh.curvymagic.bridge.GreenhouseVisualSync;
import com.cmnh.curvymagic.bridge.JarredMobEvents;
import com.cmnh.curvymagic.bridge.ManaHatchBridge;
import com.cmnh.curvymagic.client.CurvyMagicClient;
import com.cmnh.curvymagic.nailong.NailongControllerManager;
import com.cmnh.curvymagic.nailong.NailongExportCommand;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.cmnh.curvymagic.space.SpaceMultiblockEngine;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CurvyMagicMod {
    public static final String MODID = "curvy_magic";
    public static final Logger LOGGER = LoggerFactory.getLogger("CurvyMagic");
    private static boolean initialized = false;

    public static final DeferredRegister<FluidType> FLUID_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(Registries.FLUID, MODID);
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(Registries.BLOCK, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(Registries.ITEM, MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> WEAPON_ARTIFACTS =
        DATA_COMPONENTS.register(
            "weapon_artifacts",
            () -> DataComponentType.<ItemContainerContents>builder()
                .persistent(ItemContainerContents.CODEC)
                .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<FluidType, FluidType> MANA_TYPE = FLUID_TYPES.register(
        "mana",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid_type.curvy_magic.mana")
            .lightLevel(8)
            .density(500)
            .viscosity(500)
            .canConvertToSource(false)
            .canPushEntity(false)
            .canSwim(false)
            .canDrown(false))
    );

    public static final DeferredHolder<FluidType, FluidType> SOURCE_TYPE = FLUID_TYPES.register(
        "source",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid_type.curvy_magic.source")
            .lightLevel(10)
            .density(500)
            .viscosity(500)
            .canConvertToSource(false)
            .canPushEntity(false)
            .canSwim(false)
            .canDrown(false))
    );

    public static final DeferredHolder<Fluid, Fluid> MANA_FLUID = FLUIDS.register(
        "mana",
        () -> new MagicVirtualFluid(MANA_TYPE::get)
    );

    public static final DeferredHolder<Fluid, Fluid> SOURCE_FLUID = FLUIDS.register(
        "source",
        () -> new MagicVirtualFluid(SOURCE_TYPE::get)
    );

    public static final DeferredHolder<Block, JarredMobBlock> JARRED_BOOKWYRM_BLOCK = BLOCKS.register(
        "jarred_bookwyrm",
        () -> new JarredMobBlock(BlockBehaviour.Properties.of()
            .strength(0.6f)
            .sound(SoundType.GLASS)
            .noOcclusion()
            .lightLevel(s -> 10))
    );

    public static final DeferredHolder<Item, BlockItem> JARRED_BOOKWYRM_ITEM = ITEMS.register(
        "jarred_bookwyrm",
        () -> new BlockItem(JARRED_BOOKWYRM_BLOCK.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                super.appendHoverText(stack, context, tooltip, flag);
                tooltip.add(Component.translatable("curvy_magic.tooltip.jarred_bookwyrm_size").withStyle(ChatFormatting.GRAY));
            }
        }
    );

    public static final DeferredHolder<Block, TallJarredMobBlock> JARRED_SPIRIT_BLOCK = BLOCKS.register(
        "jarred_spirit",
        () -> new TallJarredMobBlock(BlockBehaviour.Properties.of()
            .strength(0.6f)
            .sound(SoundType.GLASS)
            .noOcclusion()
            .lightLevel(s -> 12))
    );

    public static final DeferredHolder<Item, BlockItem> JARRED_SPIRIT_ITEM = ITEMS.register(
        "jarred_spirit",
        () -> new BlockItem(JARRED_SPIRIT_BLOCK.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                super.appendHoverText(stack, context, tooltip, flag);
                String spiritId = JarredMobBlockEntity.readSpiritId(stack);
                String path = spiritId.contains(":") ? spiritId.substring(spiritId.indexOf(':') + 1) : spiritId;
                tooltip.add(Component.translatable(
                    "curvy_magic.tooltip.jarred_spirit_inside",
                    Component.translatable("entity.occultism." + path)
                ).withStyle(ChatFormatting.LIGHT_PURPLE));
                tooltip.add(Component.translatable("curvy_magic.tooltip.jarred_spirit_size").withStyle(ChatFormatting.GRAY));
            }
        }
    );

    public static final DeferredHolder<Block, WanjiPortalAnchorBlock> WANJI_PORTAL_ANCHOR_BLOCK = BLOCKS.register(
        "wanji_portal_anchor",
        () -> new WanjiPortalAnchorBlock(BlockBehaviour.Properties.of()
            .strength(2.5f, 12.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .lightLevel(s -> s.getValue(WanjiPortalAnchorBlock.ACTIVE) ? 14 : 5))
    );

    public static final DeferredHolder<Item, BlockItem> WANJI_PORTAL_ANCHOR_ITEM = ITEMS.register(
        "wanji_portal_anchor",
        () -> new BlockItem(WANJI_PORTAL_ANCHOR_BLOCK.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                super.appendHoverText(stack, context, tooltip, flag);
                tooltip.add(Component.translatable("curvy_magic.tooltip.wanji_anchor_1").withStyle(ChatFormatting.GOLD));
                tooltip.add(Component.translatable("curvy_magic.tooltip.wanji_anchor_2").withStyle(ChatFormatting.GRAY));
            }
        }
    );

    public static final DeferredHolder<Block, WanjiPortalCurtainBlock> WANJI_PORTAL_CURTAIN_BLOCK = BLOCKS.register(
        "wanji_portal_curtain",
        () -> new WanjiPortalCurtainBlock(BlockBehaviour.Properties.of()
            .strength(0.2f, 1.0f)
            .sound(SoundType.AMETHYST)
            .noCollission()
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(s -> 14))
    );

    public static final DeferredHolder<Block, AstralRiftCurtainBlock> ASTRAL_RIFT_CURTAIN_BLOCK = BLOCKS.register(
        "astral_rift_curtain",
        () -> new AstralRiftCurtainBlock(BlockBehaviour.Properties.of()
            .strength(0.2f, 1.0f)
            .sound(SoundType.AMETHYST)
            .noCollission()
            .noOcclusion()
            .noLootTable()
            .replaceable()
            .pushReaction(PushReaction.DESTROY)
            .lightLevel(s -> 13))
    );

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JarredMobBlockEntity>> JARRED_MOB_BE =
        BLOCK_ENTITIES.register(
            "jarred_mob",
            () -> BlockEntityType.Builder.of(
                JarredMobBlockEntity::new,
                JARRED_BOOKWYRM_BLOCK.get(),
                JARRED_SPIRIT_BLOCK.get()
            ).build(null)
        );

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WanjiPortalAnchorBlockEntity>> WANJI_PORTAL_ANCHOR_BE =
        BLOCK_ENTITIES.register(
            "wanji_portal_anchor",
            () -> BlockEntityType.Builder.of(WanjiPortalAnchorBlockEntity::new, WANJI_PORTAL_ANCHOR_BLOCK.get()).build(null)
        );

    public static final DeferredHolder<Item, Item> BACKPACK_PLUS_TEMPLATE_ITEM = ITEMS.register(
        "backpack_plus_smithing_template",
        () -> new SmithingTemplateItem(
            Component.translatable("item.curvy_magic.smithing_template.backpack_plus.applies_to").withStyle(ChatFormatting.BLUE),
            Component.translatable("item.curvy_magic.smithing_template.backpack_plus.ingredients").withStyle(ChatFormatting.BLUE),
            Component.translatable("upgrade.curvy_magic.backpack_plus").withStyle(ChatFormatting.GRAY),
            Component.translatable("item.curvy_magic.smithing_template.backpack_plus.base_slot_description"),
            Component.translatable("item.curvy_magic.smithing_template.backpack_plus.additions_slot_description"),
            List.of(ResourceLocation.withDefaultNamespace("item/empty_armor_slot_chestplate")),
            List.of(ResourceLocation.withDefaultNamespace("item/empty_slot_ingot"))
        )
    );

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<BackpackPlusSmithingRecipe>> BACKPACK_PLUS_SMITHING_SERIALIZER =
        RECIPE_SERIALIZERS.register("backpack_plus_smithing", BackpackPlusSmithingRecipe.Serializer::new);

    public static final DeferredHolder<Item, Item> ARTIFACT_INLAY_TEMPLATE_ITEM = ITEMS.register(
        "artifact_inlay_smithing_template",
        () -> new SmithingTemplateItem(
            Component.translatable("item.curvy_magic.smithing_template.artifact_inlay.applies_to").withStyle(ChatFormatting.BLUE),
            Component.translatable("item.curvy_magic.smithing_template.artifact_inlay.ingredients").withStyle(ChatFormatting.BLUE),
            Component.translatable("upgrade.curvy_magic.artifact_inlay").withStyle(ChatFormatting.GRAY),
            Component.translatable("item.curvy_magic.smithing_template.artifact_inlay.base_slot_description"),
            Component.translatable("item.curvy_magic.smithing_template.artifact_inlay.additions_slot_description"),
            List.of(
                ResourceLocation.withDefaultNamespace("item/empty_slot_sword"),
                ResourceLocation.withDefaultNamespace("item/empty_slot_axe")
            ),
            List.of(
                ResourceLocation.withDefaultNamespace("item/empty_slot_amethyst_shard"),
                ResourceLocation.withDefaultNamespace("item/empty_slot_diamond")
            )
        )
    );

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ArtifactInlaySmithingRecipe>> ARTIFACT_INLAY_SMITHING_SERIALIZER =
        RECIPE_SERIALIZERS.register("artifact_inlay_smithing", ArtifactInlaySmithingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ArtifactWithdrawalSmithingRecipe>> ARTIFACT_WITHDRAWAL_SMITHING_SERIALIZER =
        RECIPE_SERIALIZERS.register("artifact_withdrawal_smithing", ArtifactWithdrawalSmithingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ArtifactInlayExtractRecipe>> ARTIFACT_EXTRACT_CRAFTING_SERIALIZER =
        RECIPE_SERIALIZERS.register("artifact_extract_crafting",
            () -> new SimpleCraftingRecipeSerializer<>(ArtifactInlayExtractRecipe::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CURVY_MAGIC_TAB = CREATIVE_TABS.register(
        "curvy_magic",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.curvy_magic"))
            .icon(() -> new ItemStack(BACKPACK_PLUS_TEMPLATE_ITEM.get()))
            .displayItems((params, output) -> {
                output.accept(BACKPACK_PLUS_TEMPLATE_ITEM.get());
                output.accept(WANJI_PORTAL_ANCHOR_ITEM.get());
                for (var eye : AscensionItems.ALL_EYES) {
                    output.accept(eye.get());
                }
            })
            .build()
    );

    private CurvyMagicMod() {}

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        AscensionItems.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        DATA_COMPONENTS.register(modBus);
        CREATIVE_TABS.register(modBus);
        JarredMobEvents.registerEvents();
        AstralRiftManager.registerEvents();
        AscensionCommand.registerEvents();
        AscensionStationService.registerEvents();
        AscensionFlightService.registerEvents();
        DimensionGateGuard.registerEvents();
        if (ModList.get().isLoaded("sophisticatedbackpacks")) {
            BackpackPlusEvents.registerEvents();
        }
        if (ModList.get().isLoaded("l2artifacts")) {
            ArtifactInlayEvents.registerEvents();
        }
        if (ModList.get().isLoaded("botania")) {
            modBus.addListener(EventPriority.LOWEST, RegisterCapabilitiesEvent.class, ManaHatchBridge::registerCapabilities);
        }
        if (ModList.get().isLoaded("ars_nouveau")) {
            AlchemicalSourcelinkHelper.registerEvents();
        }
        if (ModList.get().isLoaded("mbd2")) {
            HatchSideConfigManager.registerEvents();
            NailongControllerManager.registerEvents();
            NailongExportCommand.registerEvents();
            FluidHatchBarHandler.registerEvents();
            GreenhouseVisualSync.registerEvents();
            GreenhousePlantingManager.registerEvents();
            SpaceMultiblockEngine.registerEvents();
        }
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CurvyMagicClient.init(modBus);
        }
        LOGGER.info("Curvy Magic module initialized inside unified CMNHcore (Magic Pipes, Backpack Plus Smithing Upgrade & Inheritance, Native Ars MobJar Census, Dual Nailong Cores & 4-Tier Hatches)");
    }

    public static boolean isManaFluid(FluidStack stack) {
        return stack != null && !stack.isEmpty() && stack.getFluid() == MANA_FLUID.get();
    }

    public static boolean isSourceFluid(FluidStack stack) {
        return stack != null && !stack.isEmpty() && stack.getFluid() == SOURCE_FLUID.get();
    }

    public static boolean isMagicFluid(FluidStack stack) {
        return isManaFluid(stack) || isSourceFluid(stack);
    }

    public static FluidStack manaStack(int amount) {
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(MANA_FLUID.get(), amount);
    }

    public static FluidStack sourceStack(int amount) {
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(SOURCE_FLUID.get(), amount);
    }
}
