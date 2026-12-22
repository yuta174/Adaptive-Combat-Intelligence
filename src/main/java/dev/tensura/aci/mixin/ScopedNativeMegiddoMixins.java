package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeMegiddo;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.water.MegiddoMagic;
import io.github.manasmods.tensura.entity.magic.barrier.*;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedNativeMegiddoMixins {
    @Mixin(value=MegiddoMagic.class,remap=false)
    abstract class Input implements ScopedNativeMegiddo.InputHook {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/ability/magic/spiritual/water/MegiddoMagic;getMegiddoBubble(Lnet/minecraft/world/entity/LivingEntity;)Lio/github/manasmods/tensura/entity/magic/barrier/MegiddoBubbleEntity;"))
        private MegiddoBubbleEntity aci$lookup(MegiddoMagic skill,LivingEntity actor,Operation<MegiddoBubbleEntity> nativeLookup,
                ManasSkillInstance i,LivingEntity a,int key,int mode){
            return ScopedNativeMegiddo.selectBody(actor,i,key,mode,()->nativeLookup.call(skill,actor));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$ray(LivingEntity a,double range,boolean first,boolean second,Operation<LivingEntity> nativeRay){
            return ScopedNativeMegiddo.selection(a,range,first,second,()->nativeRay.call(a,range,first,second));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
        private boolean aci$shotDebit(LivingEntity a,ManasSkillInstance i,int mode,float f,Operation<Boolean> debit){
            return ScopedNativeMegiddo.debit(a,i,mode,0,0,f,()->debit.call(a,i,mode,f));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$bodyDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> debit,
                ManasSkillInstance owning,LivingEntity caster,int duration,int key,int nativeMode){
            return ScopedNativeMegiddo.debit(a,i,mode,duration,key,1F,()->debit.call(a,i,mode));
        }
        @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$actualBody(Level w,Entity e,Operation<Boolean> spawn,ManasSkillInstance i,LivingEntity a,int duration,int key,int mode){
            return ScopedNativeMegiddo.spawn(w,e,a,i,mode,()->spawn.call(w,e));
        }
    }
    @Mixin(value=MegiddoBubbleEntity.class,remap=false)
    abstract class Body implements ScopedNativeMegiddo.BodyHook {
        @Override @Invoker("hasSunlight") public abstract boolean aci$nativeSunlight();
        @WrapMethod(method="startNewBeam")
        private boolean aci$start(LivingEntity t,Operation<Boolean> nativeStart){
            return ScopedNativeMegiddo.nativeStart((MegiddoBubbleEntity)(Object)this,t,()->nativeStart.call(t));
        }
        @WrapMethod(method="tick")
        private void aci$tick(Operation<Void> tick){ScopedNativeMegiddo.tick((MegiddoBubbleEntity)(Object)this,()->tick.call());}
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$beamRoster(Level w,Class<T> type,AABB box,Predicate<? super T> pred,Operation<List<T>> get){
            return ScopedNativeMegiddo.contacts((MegiddoBubbleEntity)(Object)this,w,type,box,pred,test->get.call(w,type,box,test));
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$beamHit(LivingEntity t,DamageSource s,float d,Operation<Boolean> hit){
            return ScopedNativeMegiddo.hurt((MegiddoBubbleEntity)(Object)this,t,s,d,()->hit.call(t,s,d));
        }
        @WrapOperation(method="applyFollowOwner",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/magic/barrier/MegiddoBubbleEntity;setPos(DDD)V"))
        private void aci$nativeFollow(MegiddoBubbleEntity body,double x,double y,double z,Operation<Void> move){
            ScopedNativeMegiddo.follow(body,x,y,z,()->move.call(body,x,y,z));
        }
    }
    @Mixin(value=BarrierEntity.class,remap=false)
    abstract class Parent {
        @WrapMethod(method="hitTarget()V")
        private void aci$noUnscopedBarrierContact(Operation<Void> hit){
            // This mode's actual solar damage is only the subclass beam; parent payload is empty.
            if(!ScopedNativeMegiddo.marked((Entity)(Object)this))hit.call();
        }
    }
}
