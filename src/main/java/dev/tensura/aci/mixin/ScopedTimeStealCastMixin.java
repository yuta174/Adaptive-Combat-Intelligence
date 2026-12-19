package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedTime.STEAL,remap=false)
public abstract class ScopedTimeStealCastMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/time/JuliusMagic;stealTouch(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FJ)V"))
    private void aci$nativeTouch(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource d,float hit,long seed,Operation<Void> stock){
        ScopedTime.siphon(w,a,t,d,hit,()->stock.call(w,a,t,d,hit,seed));
    }
}
