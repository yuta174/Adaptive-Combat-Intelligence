package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.EndermanShadowStep;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.ShadowMotionSkill;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ShadowMotionSkill.class,remap=false)
abstract class EndermanShadowStepMixin {
    @WrapMethod(method="onPressed")
    private void aci$admit(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> op){
        if(EndermanShadowStep.enter(i,a,key,mode))op.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
        return EndermanShadowStep.outOfEnergy(a,i,mode,()->op.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;",ordinal=1))
    private LivingEntity aci$target(LivingEntity a,double distance,boolean flag,Operation<LivingEntity> op){
        return EndermanShadowStep.select(a,op.call(a,distance,flag));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/SubordinateHelper;removeSpecificTargetInRadius(Lnet/minecraft/world/entity/Entity;DLjava/util/function/Predicate;)V"))
    private void aci$originalThreatOnly(Entity a,double radius,Predicate<Mob> filter,Operation<Void> op){
        op.call(a,radius,EndermanShadowStep.narrowThreats(a,filter));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$destination(LivingEntity a,double x,double y,double z,Operation<Void> op){
        if(!EndermanShadowStep.destination(a,x,y,z))return;
        op.call(a,x,y,z);EndermanShadowStep.moved(a);
    }
}
