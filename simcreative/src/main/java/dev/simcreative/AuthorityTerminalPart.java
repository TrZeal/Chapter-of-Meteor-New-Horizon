package dev.simcreative;

import appeng.api.parts.IPartModel;
import appeng.api.parts.IPartItem;
import appeng.parts.PartModel;
import appeng.parts.reporting.ItemTerminalPart;
import appeng.util.InteractionUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Our terminal is a real AE2 ME terminal part: it reuses AE2's original item
 * terminal geometry, indicators, cable placement and Jade integration. Its
 * geometry and indicators, with its casing and screen neutralised to grey and
 * accents recoloured to green. The right-click action opens our
 * simulated-creative catalogue instead of AE2's storage terminal.
 */
public class AuthorityTerminalPart extends ItemTerminalPart {
    private static final ResourceLocation AUTHORITY_MODEL_BASE = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "part/authority_terminal_base");
    private static final ResourceLocation AUTHORITY_MODEL_OFF = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "part/authority_terminal_off");
    private static final ResourceLocation AUTHORITY_MODEL_ON = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "part/authority_terminal_on");
    private static final ResourceLocation AUTHORITY_STATUS_OFF = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "part/authority_terminal_status_off");
    private static final ResourceLocation AUTHORITY_STATUS_ON = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "part/authority_terminal_status_on");
    private static final ResourceLocation AUTHORITY_STATUS_HAS_CHANNEL = ResourceLocation.fromNamespaceAndPath(
            SimCreativeMod.MODID, "part/authority_terminal_status_has_channel");

    private static final IPartModel AUTHORITY_MODELS_OFF = new PartModel(
            AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_OFF, AUTHORITY_STATUS_OFF);
    private static final IPartModel AUTHORITY_MODELS_ON = new PartModel(
            AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_ON, AUTHORITY_STATUS_ON);
    private static final IPartModel AUTHORITY_MODELS_HAS_CHANNEL = new PartModel(
            AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_ON, AUTHORITY_STATUS_HAS_CHANNEL);

    public AuthorityTerminalPart(IPartItem<?> item) {
        super(item);
    }

    /** Model resources that ClientEvents adds to AE2's part-model table before baking. */
    public static List<ResourceLocation> getModelIds() {
        return List.of(AUTHORITY_MODEL_BASE, AUTHORITY_MODEL_OFF, AUTHORITY_MODEL_ON,
                AUTHORITY_STATUS_OFF, AUTHORITY_STATUS_ON, AUTHORITY_STATUS_HAS_CHANNEL);
    }

    /**
     * Same state selection as AE2's terminal; the models are our grey/green
     * recolours of AE2's own base, screen and status layers.
     */
    @Override
    public IPartModel getStaticModels() {
        return this.selectModel(AUTHORITY_MODELS_OFF, AUTHORITY_MODELS_ON, AUTHORITY_MODELS_HAS_CHANNEL);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (InteractionUtil.canWrenchRotate(player.getInventory().getSelected())) {
            return super.onUseWithoutItem(player, pos);
        }
        if (player.level().isClientSide()) return true;
        if (player instanceof ServerPlayer sp) {
            if (isActive()) {
                AuthorityService.openCreative(sp);
            } else {
                sp.displayClientMessage(Component.translatable("message.simcreative.terminal_offline"), true);
            }
        }
        return true;
    }
}
