package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers",remap=false)
abstract class GrimoireWeatherBleedMixin {
    @WrapMethod(method="addBleed")
    private static void aci$exactNativeBleedBucket(ServerLevel w,LivingEntity t,DamageSource d,double growth,double threshold,double share,float max,Operation<Void> original){
        GrimoireBursts.feedBleed(w,t,d,growth,threshold,share,max,()->original.call(w,t,d,growth,threshold,share,max));
    }
    @WrapOperation(method="addBleed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$exactProc(LivingEntity t,DamageSource d,float damage,Operation<Void> original){
        if(GrimoireBursts.swarmBleedStrike(t,d,damage))original.call(t,d,damage);
    }
}
