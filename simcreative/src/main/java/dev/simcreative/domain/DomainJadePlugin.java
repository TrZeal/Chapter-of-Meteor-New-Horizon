package dev.simcreative.domain;

import dev.simcreative.SimCreativeMod;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

/**
 * Native Jade integration for the Astral Domain Simulator (simcreative:domain_simulator):
 * strictly uses Jade's native text lines and solid native progress bar (no custom cards).
 */
@WailaPlugin
public final class DomainJadePlugin implements IWailaPlugin {
    public static final ResourceLocation SIMULATOR_UID =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_simulator");
    public static final ResourceLocation AUTO_GATE_UID =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "auto_domain_gate");
    public static final ResourceLocation PROXY_UID =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "domain_proxy");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(SimulatorProvider.INSTANCE, DomainSimulatorBlockEntity.class);
        registration.registerBlockDataProvider(AutoGateProvider.INSTANCE, AutoDomainGateBlockEntity.class);
        registration.registerBlockDataProvider(ProxyProvider.INSTANCE, DomainProxyBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(SimulatorProvider.INSTANCE, DomainSimulatorBlock.class);
        registration.registerBlockComponent(AutoGateProvider.INSTANCE, AutoDomainGateBlock.class);
        registration.registerBlockComponent(ProxyProvider.INSTANCE, DomainProxyBlock.class);
    }

    private enum SimulatorProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return SIMULATOR_UID;
        }

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof DomainSimulatorBlockEntity be)) return;
            tag.putInt("sim_progress", be.progress());
            tag.putInt("sim_max", DomainSimulatorBlockEntity.PROCESS_TICKS);
            tag.putInt("sim_status", be.status());
            tag.putInt("sim_rate", be.currentFePerTick());
            ItemStack chip = be.chipStack();
            if (DomainMemoryChipItem.isImprinted(chip)) {
                tag.putString("sim_domain", DomainMemoryChipItem.domainName(chip));
                tag.putInt("sim_tier", DomainMemoryChipItem.tier(chip));
                tag.putInt("sim_stars", DomainMemoryChipItem.stars(chip));
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getServerData();
            if (!tag.contains("sim_status")) return;

            int status = tag.getInt("sim_status");
            int progress = tag.getInt("sim_progress");
            int max = Math.max(1, tag.getInt("sim_max"));
            int rate = tag.getInt("sim_rate");

            if (tag.contains("sim_domain")) {
                String name = tag.getString("sim_domain");
                int tier = tag.getInt("sim_tier");
                int stars = tag.getInt("sim_stars");
                tooltip.add(Component.translatable("jade.simcreative.simulator.target",
                                name, DomainInstance.romanTier(tier), DomainMemoryChipItem.formatStars(stars))
                        .withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.translatable("gui.simcreative.simulator.status_no_chip")
                        .withStyle(ChatFormatting.GRAY));
            }

            if (rate > 0) {
                tooltip.add(Component.translatable("gui.simcreative.simulator.rate",
                                String.format("%,d", rate))
                        .withStyle(ChatFormatting.AQUA));
            }

            if (progress > 0 || status == DomainSimulatorBlockEntity.STATUS_RUNNING) {
                float ratio = Math.max(0.0F, Math.min(1.0F, (float) progress / max));
                int pct = Math.round(ratio * 100.0F);
                IElementHelper helper = IElementHelper.get();
                int barColor = (status == DomainSimulatorBlockEntity.STATUS_RUNNING) ? 0xFFA855F7 : 0xFF94A3B8;
                tooltip.add(helper.progress(
                        ratio,
                        Component.translatable("gui.simcreative.simulator.progress", pct),
                        helper.progressStyle().color(barColor, barColor),
                        BoxStyle.getNestedBox(),
                        true));
            } else if (tag.contains("sim_domain")) {
                ChatFormatting col = (status == DomainSimulatorBlockEntity.STATUS_OUTPUT_FULL
                        || status == DomainSimulatorBlockEntity.STATUS_NO_POWER)
                        ? ChatFormatting.RED : ChatFormatting.GRAY;
                tooltip.add(DomainSimulatorScreen.statusComponent(status).copy().withStyle(col));
            }
        }
    }

    private enum AutoGateProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return AUTO_GATE_UID;
        }

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof AutoDomainGateBlockEntity be)) return;
            writeAutoGateData(tag, be);
        }

        static void writeAutoGateData(CompoundTag tag, AutoDomainGateBlockEntity be) {
            tag.putInt("ag_status", be.status());
            tag.putInt("ag_progress", be.progress());
            tag.putInt("ag_bots", be.syncedBots());
            tag.putInt("ag_keys", be.syncedKeys());
            tag.putBoolean("ag_overdrive", be.syncedOverdrive());
            tag.putInt("ag_runs", be.totalRuns());
            if (!be.domainId().isEmpty()) {
                tag.putString("ag_domain", be.domainName());
                tag.putInt("ag_tier", be.tier());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getServerData();
            if (!tag.contains("ag_status")) return;

            int status = tag.getInt("ag_status");
            int progress = tag.getInt("ag_progress");
            int bots = tag.getInt("ag_bots");
            int keys = tag.getInt("ag_keys");
            boolean overdrive = tag.getBoolean("ag_overdrive");

            if (tag.contains("ag_domain")) {
                String name = tag.getString("ag_domain");
                int tier = tag.getInt("ag_tier");
                int stars = AutoDomainGateBlockEntity.computeStarRating(Math.max(1, bots));
                tooltip.add(Component.translatable("jade.simcreative.simulator.target",
                                name, DomainInstance.romanTier(tier), DomainMemoryChipItem.formatStars(stars))
                        .withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.add(Component.translatable("gui.simcreative.auto_gate.status_idle")
                        .withStyle(ChatFormatting.GRAY));
            }

            ChatFormatting botCol = bots > 0 ? ChatFormatting.AQUA : ChatFormatting.RED;
            if (overdrive) {
                tooltip.add(Component.translatable("jade.simcreative.auto_gate.bots_overdrive", bots, keys)
                        .withStyle(botCol));
            } else {
                tooltip.add(Component.translatable("jade.simcreative.auto_gate.bots", bots, keys)
                        .withStyle(botCol));
            }

            if (progress > 0 || status == AutoDomainGateBlockEntity.STATUS_RUNNING) {
                float ratio = Math.max(0.0F, Math.min(1.0F, (float) progress / AutoDomainGateBlockEntity.MAX_PROGRESS));
                int pct = Math.round(ratio * 100.0F);
                IElementHelper helper = IElementHelper.get();
                int barColor = (status == AutoDomainGateBlockEntity.STATUS_RUNNING) ? 0xFF2DD4BF : 0xFF94A3B8;
                tooltip.add(helper.progress(
                        ratio,
                        Component.translatable("jade.simcreative.auto_gate.progress", pct),
                        helper.progressStyle().color(barColor, barColor),
                        BoxStyle.getNestedBox(),
                        true));
            } else if (tag.contains("ag_domain")) {
                ChatFormatting col = (status == AutoDomainGateBlockEntity.STATUS_OUTPUT_FULL
                        || status == AutoDomainGateBlockEntity.STATUS_NO_BOT
                        || status == AutoDomainGateBlockEntity.STATUS_NO_KEY)
                        ? ChatFormatting.RED : ChatFormatting.GRAY;
                tooltip.add(AutoDomainGateScreen.statusComponent(status).copy().withStyle(col));
            }
        }
    }

    /** Delegates Jade inspection on any of the 12 archway proxy blocks to the owning AutoDomainGate. */
    private enum ProxyProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return PROXY_UID;
        }

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof DomainProxyBlockEntity proxy)) return;
            var level = accessor.getLevel();
            if (level == null) return;
            if (level.getBlockEntity(proxy.masterPos()) instanceof AutoDomainGateBlockEntity autoBe) {
                AutoGateProvider.writeAutoGateData(tag, autoBe);
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            AutoGateProvider.INSTANCE.appendTooltip(tooltip, accessor, config);
        }
    }
}
