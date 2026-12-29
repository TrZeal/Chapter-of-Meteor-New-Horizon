package dev.simcreative.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Stack;

/**
 * Guards NeoForge's LivingEntity#damageContainers stack against EmptyStackException when a modded
 * entity (e.g., Goety Hostility's HostileWildfire.hurt, including on the client via handleDamageEvent)
 * invokes getDamageAfterMagicAbsorb / getDamageAfterArmorAbsorb outside LivingEntity.hurt's push/pop
 * lifecycle while Apothic Attributes (apoth_sunderingApplyEffect) peeks damageContainers.
 */
@Mixin(value = LivingEntity.class, priority = 500)
public abstract class LivingEntityDamageStackMixin {
    @Shadow
    protected Stack<DamageContainer> damageContainers;

    @Unique
    private int simcreative$magicDepth = 0;

    @Unique
    private DamageContainer simcreative$magicFallback = null;

    @Unique
    private int simcreative$armorDepth = 0;

    @Unique
    private DamageContainer simcreative$armorFallback = null;

    @Inject(method = "getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("HEAD"))
    private void simcreative$ensureDamageContainerMagicHead(DamageSource source, float amount,
                                                            CallbackInfoReturnable<Float> cir) {
        if (this.simcreative$magicDepth == 0 && (this.damageContainers == null || this.damageContainers.isEmpty())) {
            if (this.damageContainers == null) {
                this.damageContainers = new Stack<>();
            }
            DamageSource safeSource = source != null ? source : ((LivingEntity) (Object) this).damageSources().generic();
            this.simcreative$magicFallback = new DamageContainer(safeSource, amount);
            this.damageContainers.push(this.simcreative$magicFallback);
        }
        this.simcreative$magicDepth++;
    }

    @Inject(method = "getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"))
    private void simcreative$ensureDamageContainerMagicReturn(DamageSource source, float amount,
                                                              CallbackInfoReturnable<Float> cir) {
        if (this.simcreative$magicDepth > 0) {
            this.simcreative$magicDepth--;
        }
        if (this.simcreative$magicDepth == 0 && this.simcreative$magicFallback != null) {
            DamageContainer expected = this.simcreative$magicFallback;
            this.simcreative$magicFallback = null;
            if (this.damageContainers != null && !this.damageContainers.isEmpty()
                    && this.damageContainers.peek() == expected) {
                this.damageContainers.pop();
            }
        }
    }

    @Inject(method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("HEAD"))
    private void simcreative$ensureDamageContainerArmorHead(DamageSource source, float amount,
                                                            CallbackInfoReturnable<Float> cir) {
        if (this.simcreative$armorDepth == 0 && (this.damageContainers == null || this.damageContainers.isEmpty())) {
            if (this.damageContainers == null) {
                this.damageContainers = new Stack<>();
            }
            DamageSource safeSource = source != null ? source : ((LivingEntity) (Object) this).damageSources().generic();
            this.simcreative$armorFallback = new DamageContainer(safeSource, amount);
            this.damageContainers.push(this.simcreative$armorFallback);
        }
        this.simcreative$armorDepth++;
    }

    @Inject(method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"))
    private void simcreative$ensureDamageContainerArmorReturn(DamageSource source, float amount,
                                                              CallbackInfoReturnable<Float> cir) {
        if (this.simcreative$armorDepth > 0) {
            this.simcreative$armorDepth--;
        }
        if (this.simcreative$armorDepth == 0 && this.simcreative$armorFallback != null) {
            DamageContainer expected = this.simcreative$armorFallback;
            this.simcreative$armorFallback = null;
            if (this.damageContainers != null && !this.damageContainers.isEmpty()
                    && this.damageContainers.peek() == expected) {
                this.damageContainers.pop();
            }
        }
    }
}
