package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.beam.CleaveSlashEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNightmareCleaveBody;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.function.Supplier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedNightmareCleaveBody.SKILL,remap=false)
public abstract class ScopedNightmareCleaveInputMixin implements ScopedNightmareCleaveBody.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$begin(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedNightmareCleaveBody.enter(a,i,key,mode))cb.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> call){
        return ScopedNightmareCleaveBody.pay(a,i,mode,()->call.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/entity/beam/CleaveSlashEntity;fire(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FDFDFLjava/util/function/Supplier;)Lcom/github/hvnbael/trnightmare/entity/beam/CleaveSlashEntity;"))
    private CleaveSlashEntity aci$fire(Level w,LivingEntity a,Vec3 p,Vec3 d,float width,double height,float speed,double range,float damage,Supplier<DamageSource> src,Operation<CleaveSlashEntity> call){
        return ScopedNightmareCleaveBody.fire(w,a,p,d,width,height,speed,range,damage,src,()->call.call(w,a,p,d,width,height,speed,range,damage,src));
    }
}
