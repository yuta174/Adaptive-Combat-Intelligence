package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.flame.SunWheelVfxEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSunCircle;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedSunCircleMixins {
    private static final String H="Lcom/github/hvnbael/trnightmare/ability/flame/SunWheelHelper;";
    private static final String V="Lcom/github/hvnbael/trnightmare/entity/flame/SunWheelVfxEntity;";
    @Pseudo
    @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.SunWheelSkill",remap=false)
    public abstract static class Skill implements ScopedSunCircle.Hook {
        @WrapMethod(method="onPressed")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
            ScopedSunCircle.nativePress(i,a,key,mode,()->original.call(i,a,key,mode));
        }
        @WrapOperation(method="onPressed",require=3,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$billing(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
            return ScopedSunCircle.bill(a,i,mode,()->original.call(a,i,mode));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    public abstract static class Input {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",require=1,
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkill;II)V"))
        private void aci$keepOnlyAuthenticSunCircleRow(LivingEntity a,ManasSkill skill,int mode,int key,Operation<Void> stock){
            ScopedSunCircle.eagerHold(a,skill,mode,key,()->stock.call(a,skill,mode,key));
        }
    }
    @Pseudo
    @Mixin(targets=ScopedSunCircle.HELPER,remap=false)
    public abstract static class Helper {
        @WrapOperation(method="startSunCircle",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
        private static boolean aci$realQueue(List<?> q,Object item,Operation<Boolean> original,LivingEntity owner,float n,boolean blue){
            return ScopedSunCircle.enqueue(q,item,owner,n,blue,()->original.call(q,item));
        }
        @WrapOperation(method="hurtWithFire",at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$raw(LivingEntity t,DamageSource d,float n,Operation<Boolean> original,LivingEntity owner){
            return ScopedSunCircle.raw(owner,t,d,n,()->original.call(t,d,n));
        }
        @WrapOperation(method="hurtWithFire",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"))
        private static void aci$burn(LivingEntity t,float n,Operation<Void> original,LivingEntity owner){
            ScopedSunCircle.ignite(owner,t,n,()->original.call(t,n));
        }
    }
    @Pseudo
    @Mixin(targets=ScopedSunCircle.HELPER+"$SunCircleTask",remap=false)
    public abstract static class Task implements ScopedSunCircle.Task {
        @Accessor("owner") public abstract LivingEntity aci$owner();
        @Accessor("level") public abstract ServerLevel aci$level();
        @Accessor("damage") public abstract float aci$damage();
        @Accessor("blue") public abstract boolean aci$blue();
        @Accessor("age") public abstract int aci$age();
        @Accessor("pos") public abstract Vec3 aci$pos();
        @Accessor("dir") public abstract Vec3 aci$dir();
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("ring") public abstract SunWheelVfxEntity aci$ring();
        @WrapMethod(method="tick")
        private boolean aci$run(Operation<Boolean> original){
            return ScopedSunCircle.tick(this,()->original.call());
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=H+"findTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$target(LivingEntity a,double n,Operation<LivingEntity> original){
            return ScopedSunCircle.select(a,n,()->original.call(a,n));
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=V+"spawn(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FZI)"+V))
        private SunWheelVfxEntity aci$ring(Level w,int k,Vec3 p,Vec3 d,float scale,boolean blue,int life,Operation<SunWheelVfxEntity> original){
            return ScopedSunCircle.visual(this,k,()->original.call(w,k,p,d,scale,blue,life));
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=H+"explosion(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;ZD)V"))
        private void aci$burstFx(ServerLevel w,Vec3 p,boolean blue,double r,Operation<Void> original){
            ScopedSunCircle.visual(this,4,()->{original.call(w,p,blue,r);return true;});
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=
            "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <E extends Entity> List<E> aci$scan(ServerLevel w,Class<E> type,AABB b,Predicate<? super E> test,Operation<List<E>> original){
            return ScopedSunCircle.scan(this,w,type,b,()->original.call(w,type,b,test));
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=H+"hurtWithFire(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)V"))
        private void aci$strike(LivingEntity a,LivingEntity t,float n,Operation<Void> original){
            ScopedSunCircle.strike(this,a,t,n,()->original.call(a,t,n));
        }
    }
    @Pseudo
    @Mixin(targets="com.github.hvnbael.trnightmare.entity.flame.SunWheelVfxEntity",remap=false)
    public abstract static class Visual {
        @WrapOperation(method="spawn",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$insertion(Level w,Entity v,Operation<Boolean> original,Level level,int kind){
            return ScopedSunCircle.spawn(w,v,kind,()->original.call(w,v));
        }
    }
}
