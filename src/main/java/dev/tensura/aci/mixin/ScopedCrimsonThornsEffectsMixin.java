package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCrimsonThorns;
import dev.tensura.aci.ScopedHaemalCrown;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite",remap=false)
abstract class ScopedCrimsonThornsEffectsMixin {
    @WrapOperation(method="spill",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private static void aci$selfHealthIFrame(LivingEntity actor,int reset,Operation<Void> stock){
        if(ScopedHaemalCrown.convertingSelf(actor))ScopedHaemalCrown.convertedReset(actor,reset,()->stock.call(actor,reset));
        else ScopedCrimsonThorns.reset(actor,reset,()->stock.call(actor,reset));
    }
    @WrapOperation(method="spill",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$actualSourceDebit(LivingEntity actor,DamageSource d,float n,Operation<Boolean> stock){
        return ScopedHaemalCrown.convertingSelf(actor)?ScopedHaemalCrown.convertedHurt(actor,d,n,()->stock.call(actor,d,n))
            :ScopedCrimsonThorns.selfHurt(actor,d,n,()->stock.call(actor,d,n));
    }
    @WrapMethod(method="crimsonThorns")
    private static float aci$ownedStrike(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource d,float n,long seed,Operation<Float> stock){
        return ScopedCrimsonThorns.strike(w,a,t,d,n,()->stock.call(w,a,t,d,n,seed));
    }
    @WrapOperation(method="crimsonThorns",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private static boolean aci$foreignBleed(LivingEntity victim,Holder<MobEffect> effect,Operation<Boolean> stock,
                                            ServerLevel w,LivingEntity caster,LivingEntity target,DamageSource d,float n,long seed){
        return ScopedCrimsonThorns.noConsume(caster)&&stock.call(victim,effect);
    }
    @WrapOperation(method="crimsonThorns",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$originalHit(LivingEntity victim,DamageSource d,float n,boolean reset,Operation<Boolean> stock,
                                            ServerLevel w,LivingEntity caster,LivingEntity target,DamageSource source,float total,long seed){
        return ScopedCrimsonThorns.hit(caster,victim,d,n,reset,()->stock.call(victim,d,n,reset));
    }
}
