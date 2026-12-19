package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinElement;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMerlinPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"MerlinMagicHelper",remap=false)
public abstract class ScopedMerlinEffectsMixin {
    private static final String H="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinMagicHelper";
    @WrapOperation(method="launchBall",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admit(List<Object> q,Object rec,Operation<Boolean> stock,Magic magic,ManasSkillInstance i,LivingEntity a){
        return ScopedMerlinPress.admit(q,rec,magic,i,a,()->stock.call(q,rec));
    }
    @Inject(method="tickBalls",at=@At("HEAD"))
    private static void aci$sweep(CallbackInfo ci){ScopedMerlinPress.sweep(ScopedMerlinQueue.aci$balls());}
    @WrapOperation(method="tickBalls",at=@At(value="INVOKE",
        target=H+";impact("+H+"$Ball;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;)V"),require=2)
    private static void aci$impact(@Coerce Object rec,LivingEntity a,Vec3 point,LivingEntity t,Operation<Void> stock){
        ScopedMerlinPress.impact(rec,a,point,t,()->stock.call(rec,a,point,t));
    }
    @WrapOperation(method="impact",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyOriginal(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> test,
                                                Operation<List<T>> stock,@Coerce Object rec){
        return ScopedMerlinPress.impactTargets(rec,w,type,()->stock.call(w,type,box,test));
    }
    @WrapOperation(method="impact",at=@At(value="INVOKE",
        target=H+";hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinElement;FF)Z"),require=2)
    private static boolean aci$nativeDirect(Magic m,ManasSkillInstance i,LivingEntity a,LivingEntity t,MerlinElement k,float d,float s,Operation<Boolean> orig){
        return ScopedMerlinPress.harm(m,i,a,t,k,d,s,()->orig.call(m,i,a,t,k,d,s));
    }
    @WrapOperation(method="applyElement",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=7)
    private static boolean aci$effect(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
        return ScopedMerlinPress.effect(t,e,a)&&stock.call(t,e,a);
    }
    @WrapOperation(method="applyElement",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForTicks(I)V"))
    private static void aci$fire(LivingEntity t,int time,Operation<Void> stock){if(ScopedMerlinPress.motion(t))stock.call(t,time);}
    @WrapOperation(method="applyElement",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;clearFire()V"))
    private static void aci$noForeignFireRemoval(LivingEntity t,Operation<Void> stock){if(ScopedMerlinPress.resetNativeFire(t))stock.call(t);}
    @WrapOperation(method="applyElement",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setTicksFrozen(I)V"))
    private static void aci$freeze(LivingEntity t,int n,Operation<Void> stock){if(ScopedMerlinPress.motion(t))stock.call(t,n);}
    @WrapOperation(method="applyElement",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$nativePush(LivingEntity t,Vec3 origin,double f,Operation<Void> stock){
        if(ScopedMerlinPress.motion(t))stock.call(t,origin,f);
    }
    @WrapOperation(method="applyElement",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$slowFall(LivingEntity t,Vec3 v,Operation<Void> stock){if(ScopedMerlinPress.motion(t))stock.call(t,v);}
}
