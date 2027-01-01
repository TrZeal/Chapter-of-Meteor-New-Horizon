package dev.simcreative;

import com.cmnh.curvymagic.space.W4ProductionLedger;
import dev.simcreative.domain.DomainEventHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ModEvents {
    private ModEvents() { }

    private static int tickCounter;

    public static void register() {
        DomainEventHandler.register();
        W4ProductionLedger.registerTeamChangeListener();
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, ModCommands::register);
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, e -> {
            UnitTierConfig.reload();
            GameplayConfig.reload();
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> {
            AbilityEngine.restoreAll(e.getServer());
            AuthorityService.forgetAllPlayers();
            AuthorityPortEngine.clearCooldowns();
            W4ProductionLedger.clearDeferredTeamSyncForServer(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            UnitTierConfig.clearServerSnapshot();
        });
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, AbilityEngine::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class, AbilityEngine::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(ArrowLooseEvent.class, AbilityEngine::onArrowLoose);
        NeoForge.EVENT_BUS.addListener(LivingEntityUseItemEvent.Stop.class, AbilityEngine::onUseItemStop);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, AbilityEngine::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.ItemCraftedEvent.class, QuestProgress::onItemCrafted);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            Player p = e.getEntity();
            if (p instanceof ServerPlayer sp) AbilityEngine.tick(sp);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                AbilityEngine.forget(sp);
                AuthorityService.forgetPlayer(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, UnitTierConfig.toClientPayload());
                AuthorityService.sendCatalog(sp);
                W4ProductionLedger.syncPlayerState(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                AuthorityService.sendCatalog(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            W4ProductionLedger.drainDeferredTeamSyncForServer(e.getServer());
            if (++tickCounter >= 20) {
                tickCounter = 0;
                AuthorityService.refreshOnline(e.getServer());
            }
        });
    }
}
