package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCoreMusician;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.MusicianSkill;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=MusicianSkill.class,remap=false)
abstract class ScopedCoreMusicianMixin implements ScopedCoreMusician.Woven {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int k,int mode,Operation<Void> nativePress){
        if(ScopedCoreMusician.entry(a,i,k,mode))nativePress.call(i,a,k,mode);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeBill(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> bill){
        return ScopedCoreMusician.payment(a,i,mode,()->bill.call(a,i,mode));
    }
    @WrapOperation(method={"sonicBlast","soundWave"},require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$select(Level w,Class<T> type,AABB bounds,Predicate<? super T> nativeFilter,Operation<List<T>> original,ManasSkillInstance i,LivingEntity a,Level ignored,int mode){
        return ScopedCoreMusician.roster(w,type,bounds,nativeFilter,i,a,mode,filter->original.call(w,type,bounds,filter));
    }
    @WrapOperation(method={"sonicBlast","soundWave"},require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity t,DamageSource source,float damage,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,Level ignored,int mode){
        return ScopedCoreMusician.hurt(t,source,damage,i,a,mode,()->original.call(t,source,damage));
    }
    @WrapOperation(method={"sonicBlast","soundWave"},require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/effect/EffectStorage;setCameraShake(Lnet/minecraft/world/entity/LivingEntity;FI)V"))
    private void aci$cue(LivingEntity t,float strength,int duration,Operation<Void> original,ManasSkillInstance i,LivingEntity a,Level ignored,int mode){
        if(ScopedCoreMusician.camera(t,strength,duration,a,mode))original.call(t,strength,duration);
    }
}
