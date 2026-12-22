package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DemonChannels;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=DemonChannels.GOK_BODY,remap=false)
abstract class ScopedGokuenchoBodyMixin implements DemonChannels.GokBody{
    @Shadow private ManasSkillInstance skill;
    @Shadow @Final private static EntityDataAccessor<Integer> TARGET;
    @Shadow public abstract boolean landed();
    @Override public ManasSkillInstance aci$gokSkill(){return skill;}
    @Override public int aci$gokTarget(){return ((Entity)(Object)this).getEntityData().get(TARGET);}
    @Override public boolean aci$gokLanded(){return landed();}
    @WrapOperation(method="launch",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private static boolean aci$nativeBody(Level w,Entity b,Operation<Boolean> original,
            LivingEntity actor,LivingEntity target,ManasSkillInstance i){
        return DemonChannels.gokInsert(w,b,actor,target,i,()->original.call(w,b));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$validateOwnedFlight(CallbackInfo ci){
        if(!DemonChannels.gokStep((Entity)(Object)this))ci.cancel();
    }
    @WrapOperation(method="tickServer",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntity(I)Lnet/minecraft/world/entity/Entity;"),require=1)
    private Entity aci$exactNativeTarget(ServerLevel w,int id,Operation<Entity> original){
        return DemonChannels.gokReadTarget((Entity)(Object)this,original.call(w,id));
    }
    @WrapOperation(method={"scorch","blast"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=2)
    private List<LivingEntity> aci$noBystanderRoster(ServerLevel w,Class<LivingEntity> type,AABB b,Predicate<LivingEntity> each,Operation<List<LivingEntity>> original){
        Entity body=(Entity)(Object)this;
        if(!DemonChannels.gokMarked(body))return original.call(w,type,b,each);
        Predicate<LivingEntity> scoped=t->DemonChannels.gokAllow(body,t)&&each.test(t);
        return original.call(w,type,b,scoped);
    }
    @WrapOperation(method={"scorch","blast"},at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD),require=2)
    private void aci$onlyOwnedIFrames(LivingEntity target,int value,Operation<Void> original){
        if(DemonChannels.gokAllow((Entity)(Object)this,target))original.call(target,value);
    }
    @WrapOperation(method={"scorch","blast"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
    private boolean aci$exactNativeDamage(LivingEntity t,DamageSource src,float amount,Operation<Boolean> original){
        return DemonChannels.gokHurt((Entity)(Object)this,t,src,amount)&&original.call(t,src,amount);
    }
    @WrapOperation(method={"scorch","blast"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"),require=2)
    private void aci$ownedVanillaIgnition(LivingEntity t,float seconds,Operation<Void> original){
        DemonChannels.gokIgnite((Entity)(Object)this,t,seconds,()->original.call(t,seconds));
    }
    @WrapOperation(method="blast",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),require=1)
    private void aci$ownedPush(LivingEntity t,Vec3 v,Operation<Void> original){
        if(DemonChannels.gokAllow((Entity)(Object)this,t)&&(!DemonChannels.gokMarked((Entity)(Object)this)||Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=25D))original.call(t,v);
    }
    @WrapOperation(method="blast",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
    private void aci$ownedMotionCue(LivingEntity t,boolean value,Operation<Void> original){
        if(DemonChannels.gokAllow((Entity)(Object)this,t))original.call(t,value);
    }
    @WrapOperation(method={"tickServer","blast"},at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/world/TensuraGameRules;canSkillGrief(Lnet/minecraft/world/level/Level;)Z"),require=2)
    private boolean aci$neverOwnedGrief(Level w,Operation<Boolean> original){
        return !DemonChannels.gokMarked((Entity)(Object)this)&&original.call(w);
    }
    @WrapMethod(method="trailFire")
    private void aci$noOwnedTrailFire(ServerLevel w,Vec3 p,Operation<Void> original){
        if(!DemonChannels.gokMarked((Entity)(Object)this))original.call(w,p);
    }
}
