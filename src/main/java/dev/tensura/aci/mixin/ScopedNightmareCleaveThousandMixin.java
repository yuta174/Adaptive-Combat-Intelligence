package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.beam.CleaveSlashEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNightmareCleaveBody;
import dev.tensura.aci.ScopedThousandCuts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets=ScopedThousandCuts.IMPL,remap=false)
public abstract class ScopedNightmareCleaveThousandMixin implements ScopedThousandCuts.Hook {
    @Unique private static final String aci$FEE="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z";
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedThousandCuts.beforePress(a,i,key,mode))cb.cancel();
    }
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true)
    private void aci$held(ManasSkillInstance i,LivingEntity a,int tick,int mode,CallbackInfoReturnable<Boolean> cb){
        if(!ScopedThousandCuts.beforeHeld(a,i,tick,mode))cb.setReturnValue(false);
    }
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true)
    private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,CallbackInfo cb){
        if(!ScopedThousandCuts.beforeRelease(a,i,key,mode))cb.cancel();
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=aci$FEE))
    private boolean aci$slashFee(LivingEntity a,double aura,double mp,Operation<Boolean> call){
        return ScopedThousandCuts.fee(a,mp,aura,false,()->call.call(a,aura,mp));
    }
    @WrapOperation(method="finish",at=@At(value="INVOKE",target=aci$FEE))
    private boolean aci$finisherFee(LivingEntity a,double aura,double mp,Operation<Boolean> call){
        return ScopedThousandCuts.fee(a,mp,aura,true,()->call.call(a,aura,mp));
    }
    @WrapOperation(method="slash",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$select(Level world,Class<LivingEntity> type,AABB b,Predicate<? super LivingEntity> mask,
                                          Operation<List<LivingEntity>> call,ManasSkillInstance i,LivingEntity a,int current,int mode){
        return ScopedThousandCuts.select(a,b,()->call.call(world,type,b,mask));
    }
    @WrapOperation(method="slash",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$iFrames(LivingEntity t,int n,Operation<Void> call,ManasSkillInstance i,LivingEntity a,int current,int mode){
        ScopedThousandCuts.frames(a,t,n,()->call.call(t,n));
    }
    @WrapOperation(method="slash",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hurt(LivingEntity t,DamageSource source,float n,Operation<Boolean> call,
                              ManasSkillInstance i,LivingEntity a,int current,int mode){
        return ScopedThousandCuts.hit(a,t,source,n,()->call.call(t,source,n));
    }
    @WrapOperation(method="finish",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/entity/beam/CleaveSlashEntity;fire(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FDFDFLjava/util/function/Supplier;)Lcom/github/hvnbael/trnightmare/entity/beam/CleaveSlashEntity;"))
    private CleaveSlashEntity aci$fire(Level w,LivingEntity a,Vec3 p,Vec3 d,float width,double height,float speed,double range,float damage,
                                             Supplier<DamageSource> src,Operation<CleaveSlashEntity> call){
        return ScopedNightmareCleaveBody.fire(w,a,p,d,width,height,speed,range,damage,src,()->call.call(w,a,p,d,width,height,speed,range,damage,src));
    }
}
