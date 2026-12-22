package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCometAzur;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCometAzur.TYPE,remap=false)
abstract class GrimoireCometHeldMixin implements ScopedCometAzur.Woven {
    @WrapMethod(method="onHeld")
    private boolean aci$entry(ManasSkillInstance i,LivingEntity a,int clock,int mode,Operation<Boolean> call){
        return ScopedCometAzur.entry(a,i,clock,mode,()->call.call(i,a,clock,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$open(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> call){
        return ScopedCometAzur.open(a,i,mode,()->call.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$upkeep(LivingEntity a,double ap,double mp,Operation<Boolean> call){
        return ScopedCometAzur.upkeep(a,ap,mp,()->call.call(a,ap,mp));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/GrimoireSpells;beam(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;DZLnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void aci$nativeBeam(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,boolean pierce,DamageSource d,float damage,Operation<Void> call){
        ScopedCometAzur.beam(w,a,from,to,width,pierce,d,damage,()->call.call(w,a,from,to,width,pierce,d,damage));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$selfSlow(LivingEntity a,MobEffectInstance status,Operation<Boolean> call){
        return ScopedCometAzur.slow(a,status,()->call.call(a,status));
    }
}
