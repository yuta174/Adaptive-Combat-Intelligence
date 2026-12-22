package dev.tensura.aci.mixin;

import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedAscensionDisintegration;
import dev.tensura.aci.ScopedAzraelRetribution;
import dev.tensura.aci.ScopedSarielFortitudeDrain;
import dev.tensura.aci.ScopedAstarothPhantasmal;
import dev.tensura.aci.ScopedZombieBreath;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Don't call the shield's real reserve-owning absorber on a scoped protected impact. */
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.event.KindnessSoulHandler",remap=false)
abstract class ScopedDisintegrationKindnessMixin {
    private static final String ABSORB="Lcom/github/hvnbael/trnightmare/entity/soul/KindnessShieldEntity;absorb(Lnet/minecraft/world/entity/LivingEntity;FZ)F";

    @Inject(method="onIncomingDamage",require=1,cancellable=true,at=@At(value="INVOKE",target=ABSORB))
    private static void aci$declineBeforeRealPhysicalShieldBill(LivingIncomingDamageEvent e,CallbackInfo ci){
        if(ScopedAscensionDisintegration.protectedPhysical(e.getEntity(),e.getSource())){
            e.setCanceled(true);
            ci.cancel();
        }
    }
    @Inject(method="lambda$onCommonSetup$0",require=1,cancellable=true,at=@At(value="INVOKE",target=ABSORB))
    private static void aci$declineBeforeRealSpiritShieldBill(LivingEntity t,Entity a,float raw,Changeable<?> resistance,Changeable<?> damage,
            Changeable<?> source,CallbackInfoReturnable<EventResult> cb){
        if(dev.tensura.aci.ScopedConstellationMark.protectedSpirit(t,a,source)||ScopedAscensionDisintegration.protectedSpirit(t,a)||ScopedAzraelRetribution.protectedSpirit(t,a)||ScopedSarielFortitudeDrain.protectedSpirit(t,a)||ScopedAstarothPhantasmal.protectedSpirit(t,a)||ScopedZombieBreath.protectedSpirit(t,a))cb.setReturnValue(EventResult.interruptFalse());
    }
}

