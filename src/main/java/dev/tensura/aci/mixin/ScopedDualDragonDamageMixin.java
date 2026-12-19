package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDualDragonForms;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.DualDragonHandler",remap=false)
abstract class ScopedDualDragonDamageMixin {
    @WrapOperation(method="onIncomingDamage",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/DualDragon;damageTaken(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private static float aci$originalDefense(LivingEntity a,float damage,Operation<Float> stock,LivingIncomingDamageEvent hit){
        return ScopedDualDragonForms.incoming(a,hit.getSource())?stock.call(a,damage):damage;
    }
    @WrapOperation(method="onDamagePost",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/DualDragonAttacks;spike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$oneRetaliation(LivingEntity a,LivingEntity t,Operation<Void> stock,LivingDamageEvent.Post hit){
        if(ScopedDualDragonForms.originalMelee(a,t,hit.getSource()))stock.call(a,t);
    }
}
