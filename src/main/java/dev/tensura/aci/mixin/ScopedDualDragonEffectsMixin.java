package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDualDragonForms;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragonAttacks",remap=false)
abstract class ScopedDualDragonEffectsMixin {
    @WrapMethod(method="dash")
    private static boolean aci$noAdditionalJumpTeleport(LivingEntity a,Operation<Boolean> stock){
        return ScopedDualDragonForms.innateControl(a)&&stock.call(a);
    }
    @WrapOperation(method="spike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/DualDragonAttacks;later(Lnet/minecraft/server/level/ServerLevel;ILjava/lang/Runnable;)V"))
    private static void aci$exactSpikingCallback(ServerLevel w,int ticks,Runnable callback,Operation<Void> stock,LivingEntity a,LivingEntity t){
        stock.call(w,ticks,ScopedDualDragonForms.spikeTask(a,t,w,ticks,callback));
    }
    @WrapOperation(method="lambda$spike$2",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void aci$nativePushAfterRecheck(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        if(ScopedDualDragonForms.spikeWrite(t))stock.call(t,x,y,z);
    }
}
