package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTrueDragonFreezingBreath;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedTrueDragonFreezingBreath.IMPL,remap=false)
abstract class ScopedTrueDragonFreezingBreathMixin implements ScopedTrueDragonFreezingBreath.Hook {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int k,int m,Operation<Void> stock){
        if(ScopedTrueDragonFreezingBreath.enter(a,i,k,m))stock.call(i,a,k,m);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedTrueDragonFreezingBreath.pay(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$oldCue(LivingEntity a,Holder<MobEffect> e,Operation<Boolean> stock){
        return ScopedTrueDragonFreezingBreath.removeCue(a,e,()->stock.call(a,e));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$nativeCue(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock){
        return ScopedTrueDragonFreezingBreath.cue(a,e,()->stock.call(a,e));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$roster(Level level,Class<T> c,AABB b,Predicate<? super T> p,
            Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a,int k,int mode){
        return ScopedTrueDragonFreezingBreath.roster(a,level,c,b,p,q->stock.call(level,c,b,q));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$nativeIframes(LivingEntity t,int value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,int k,int mode){
        if(ScopedTrueDragonFreezingBreath.reset(a,t,value))stock.call(t,value);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeHurt(LivingEntity t,DamageSource s,float value,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int k,int mode){
        return ScopedTrueDragonFreezingBreath.hit(a,t,s,value,()->stock.call(t,s,value));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeFrost(LivingEntity t,MobEffectInstance e,Entity source,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int k,int mode){
        return ScopedTrueDragonFreezingBreath.frost(a,t,e,source,()->stock.call(t,e,source));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/TrueDragonGrief;allowed(Lnet/minecraft/world/level/Level;)Z"))
    private boolean aci$nativeNoTerrain(Level w,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int k,int mode){
        return ScopedTrueDragonFreezingBreath.grief(a,()->stock.call(w));
    }
}
