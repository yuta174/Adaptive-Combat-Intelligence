package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreCube;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets=ScopedCoreCube.SKILL,remap=false)
abstract class ScopedCoreCubeInputMixin implements ScopedCoreCube.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),require=1)
    private void aci$nativePress(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo ci){
        ScopedCoreCube.entry(a,i,-1,k,m,false); // No sneak: native press does not touch an existing cube.
    }
    @Inject(method="onRelease",at=@At("HEAD"),require=1)
    private void aci$nativeRelease(ManasSkillInstance i,LivingEntity a,int held,int k,int m,CallbackInfo ci){
        ScopedCoreCube.entry(a,i,held,k,m,true);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedCoreCube.debit(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$target(LivingEntity a,double range,boolean allies,boolean los,Operation<LivingEntity> stock){
        return ScopedCoreCube.select(a,range,allies,los,()->stock.call(a,range,allies,los));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level w,Entity e,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int held,int key,int m){
        return ScopedCoreCube.body(w,e,a,()->stock.call(w,e));
    }
}
