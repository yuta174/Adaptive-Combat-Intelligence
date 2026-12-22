package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedNuclearProtection;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.KindnessSoulHandler",remap=false)
abstract class ScopedNuclearProtectionMixin {
    @Inject(method="onIncomingDamage",require=1,cancellable=true,at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/entity/soul/KindnessShieldEntity;absorb(Lnet/minecraft/world/entity/LivingEntity;FZ)F"))
    private static void aci$doNotSpendAForeignShield(LivingIncomingDamageEvent e,CallbackInfo ci){
        if(dev.tensura.aci.ScopedDivineSaiga.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedConstellationMark.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedAmaterasuPetals.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedTuskNails.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedSunCleaver.blocked(e.getEntity(),e.getSource())
            ||dev.tensura.aci.ScopedDelivererLight.blocked(e.getEntity(),e.getSource())
            ||dev.tensura.aci.ScopedAgniWave.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedSunCircle.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedExterminateRay.blocked(e.getEntity(),e.getSource())||ScopedNuclearProtection.blocked(e.getSource())||dev.tensura.aci.ScopedAscensionVenom.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedAscensionPrickly.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedZombieBreath.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedAscensionBloodAmplifier.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedHatefulShiver.blocked(e.getEntity(),e.getSource())||dev.tensura.aci.ScopedPrideCopy.blocked(e.getEntity(),e.getSource())){e.setCanceled(true);ci.cancel();}
    }
}
