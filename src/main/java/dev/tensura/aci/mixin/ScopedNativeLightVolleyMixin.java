package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeLightVolley;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.projectile.LightArrowProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets=ScopedNativeLightVolley.SOLAR_MAGIC,remap=false)
abstract class ScopedNativeLightVolleyMixin implements ScopedNativeLightVolley.ReleaseCapability{
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$claimVolley(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,CallbackInfo ci){
        if(!ScopedNativeLightVolley.enter(a,i,ticks,key,mode))ci.cancel();
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$billVolley(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedNativeLightVolley.pay(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"),require=1)
    private LivingEntity aci$selectOriginal(LivingEntity a,double range,boolean first,boolean second,Operation<LivingEntity> original){
        return ScopedNativeLightVolley.select(a,range,first,second,original.call(a,range,first,second));
    }
    @WrapOperation(method="spawnLightArrows",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/LightArrowProjectile;shootFromRot(Lnet/minecraft/world/phys/Vec3;)V"),require=1)
    private void aci$validateNativeVector(LightArrowProjectile b,Vec3 direction,Operation<Void> original,
                                       ManasSkillInstance i,LivingEntity a,Vec3 point,int count,double spread,int mode){
        ScopedNativeLightVolley.launch(b,direction,a,()->original.call(b,direction));
    }
    @WrapOperation(method="spawnLightArrows",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private boolean aci$bindNewVolleyBody(Level w,Entity ent,Operation<Boolean> original,
                                       ManasSkillInstance i,LivingEntity a,Vec3 point,int count,double spread,int mode){
        return ScopedNativeLightVolley.insert(w,ent,i,a,point,count,spread,mode,()->original.call(w,ent));
    }
}
