package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.tusk.TuskNailEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTuskNails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedTuskNailMixins {
    @Pseudo
    @Mixin(targets=ScopedTuskNails.TYPE,remap=false)
    public abstract static class Skill implements ScopedTuskNails.Woven {
        @WrapMethod(method="onPressed")
        private void aci$input(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedTuskNails.nativePress(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int age,int mode,Operation<Boolean> stock){
            return ScopedTuskNails.nativeHeld(i,a,age,mode,()->stock.call(i,a,age,mode));
        }
        @WrapMethod(method="fireNail")
        private void aci$nativeClip(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedTuskNails.nativeFire(i,a,()->stock.call(i,a));
        }
    }

    @Pseudo
    @Mixin(targets="com.github.hvnbael.trnightmare.entity.tusk.TuskNailEntity",remap=false)
    public abstract static class Nail implements ScopedTuskNails.Body {
        @Accessor("damage") public abstract float aci$damage();
        @Accessor("widen") public abstract double aci$widen();
        @Accessor("life") public abstract int aci$life();
        private TuskNailEntity aci$self(){return (TuskNailEntity)(Object)this;}
        @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$nativeBody(Level world,Entity e,Operation<Boolean> stock,LivingEntity a,Vec3 start,Vec3 v,
                                            float n,boolean spin,boolean wormhole,double widen,int life){
            return ScopedTuskNails.spawn(world,e,a,start,v,n,spin,wormhole,widen,life,()->stock.call(world,e));
        }
        @WrapMethod(method="tick")
        private void aci$flight(Operation<Void> stock){ScopedTuskNails.tick(aci$self(),()->stock.call());}
        @WrapMethod(method="strike")
        private void aci$original(ServerLevel w,Entity t,Vec3 at,Operation<Void> stock){
            ScopedTuskNails.impact(aci$self(),w,t,at,()->stock.call(w,t,at));
        }
        @WrapOperation(method="strike",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"))
        private void aci$timer(Entity t,int age,Operation<Void> stock){ScopedTuskNails.iframe(aci$self(),t,age,()->stock.call(t,age));}
        @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$ownedDamage(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedTuskNails.hurt(aci$self(),t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/skill/unique/TuskSkill;reward(Lnet/minecraft/world/entity/LivingEntity;Z)V"))
        private void aci$trueReward(LivingEntity a,boolean spin,Operation<Void> stock){
            ScopedTuskNails.reward(aci$self(),a,spin,()->stock.call(a,spin));
        }
    }
}
