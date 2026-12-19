package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SalamanderFireRay;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.fire.FireMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=FireMagic.class,remap=false)
abstract class SalamanderFireRayMixin {
    @WrapMethod(method="onRelease")
    private void aci$exactFire(ManasSkillInstance i,LivingEntity a,int duration,int slot,int mode,Operation<Void> op){
        if(SalamanderFireRay.claim(a,i,mode))op.call(i,a,duration,slot,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DDZZZ)Lnet/minecraft/world/entity/Entity;"))
    private Entity aci$exactEntity(LivingEntity a,double range,double width,boolean first,boolean second,boolean third,Operation<Entity> op){
        return SalamanderFireRay.select(a,op.call(a,range,width,first,second,third),range);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/world/TensuraGameRules;canSkillGrief(Lnet/minecraft/world/level/Level;)Z"))
    private boolean aci$neverTerrain(Level l,Operation<Boolean> op){return !SalamanderFireRay.scoped()&&op.call(l);}
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$beforeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
        return !SalamanderFireRay.mayDebit(a,i,mode)||op.call(a,i,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
    private void aci$igniteOnlyOriginal(LivingEntity t,int ticks,Operation<Void> op){
        if(SalamanderFireRay.mayIgnite(t,ticks))op.call(t,ticks);
    }
}
