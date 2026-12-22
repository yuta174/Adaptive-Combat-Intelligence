package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
abstract class ScopedNativePegasusContactCallerMixin {
    @Unique private static final String HIT="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z";

    @WrapOperation(method=HIT,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$enterScopedPegasusImpact(Entity target,DamageSource source,float amount,Operation<Boolean> stock){
        Entity self=(Entity)(Object)this;
        if(!ScopedNativeSummons.marked(self))return stock.call(target,source,amount);
        return target instanceof LivingEntity living
            &&ScopedNativePegasusContactFrame.hit(self,living,source,amount,()->stock.call(target,source,amount));
    }

    @WrapOperation(method=HIT,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"),require=1)
    private void aci$enterScopedPegasusImpulse(LivingEntity target,double power,double x,double z,Operation<Void> stock){
        Entity self=(Entity)(Object)this;
        if(!ScopedNativeSummons.marked(self)){stock.call(target,power,x,z);return;}
        ScopedNativePegasusContactFrame.knock(self,target,()->stock.call(target,power,x,z));
    }
}
