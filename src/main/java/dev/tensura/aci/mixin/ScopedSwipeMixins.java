package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedSwipe;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.event.TensuraEntityEvents.SpatialMovementEvent;
import io.github.manasmods.tensura.storage.player.WarpPoint.TransmissionType;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedSwipeMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String E="Lnet/minecraft/world/entity/Entity;";
    String R="onRelease("+I+L+"III)V";
    @Pseudo @Mixin(targets=ScopedSwipe.TYPE,remap=false)
    abstract class Provider implements ScopedSwipe.Woven {
        @WrapMethod(method=R)
        private void aci$oneExactRelease(ManasSkillInstance i,LivingEntity a,int n,int slot,int mode,Operation<Void> stock){
            ScopedSwipe.release(i,a,n,slot,mode,()->stock.call(i,a,n,slot,mode));
        }
        @WrapOperation(method=R,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$onceRealFee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedSwipe.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=R,require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$paidStockCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock){
            ScopedSwipe.cooldown(i,mode,cd,()->stock.call(i,cd,mode));
        }
        @WrapOperation(method=R,require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private List<LivingEntity> aci$readWholeNativeSample(Level w,Class<LivingEntity> type,AABB box,Predicate<? super LivingEntity> p,
                Operation<List<LivingEntity>> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedSwipe.roster(w,type,box,i,a,()->stock.call(w,type,box,p));
        }
        @WrapOperation(method=R,require=3,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/event/TensuraEntityEvents$SpatialMovementEvent;transmission("+E+E+"Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/tensura/storage/player/WarpPoint$TransmissionType;)Ldev/architectury/event/EventResult;"))
        private EventResult aci$exactNativeDecision(SpatialMovementEvent event,Entity moving,Entity source,Changeable<Vec3> point,
                TransmissionType why,Operation<EventResult> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedSwipe.transmission(moving,source,point,why,i,a,()->stock.call(event,moving,source,point,why));
        }
        @WrapOperation(method=R,require=3,at=@At(value="INVOKE",target=L+"unRide()V"))
        private void aci$confirmedUnridden(LivingEntity t,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedSwipe.unride(t,i,a,()->stock.call(t));
        }
        @WrapOperation(method=R,require=3,at=@At(value="INVOKE",target=L+"teleportTo(DDD)V"))
        private void aci$exactNativeTeleport(LivingEntity t,double x,double y,double z,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedSwipe.move(t,x,y,z,i,a,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method=R,require=3,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hasImpulse:Z"))
        private void aci$originalNativeImpulse(LivingEntity t,boolean value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedSwipe.impulse(t,value,i,a,()->stock.call(t,value));
        }
        @WrapOperation(method=R,require=1,at=@At(value="INVOKE",target=L+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$originalNativeDamage(LivingEntity t,DamageSource source,float amount,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedSwipe.damage(t,source,amount,i,a,()->stock.call(t,source,amount));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Storage {
        private static final String DISPATCH="handleSkillRelease("+I+"IIZ)V";
        private static final String START="startHoldSkill("+I+"II)Z";
        private static final String READ="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;";

        @WrapMethod(method=START)
        private boolean aci$enterOriginalPress(ManasSkillInstance i,int key,int mode,Operation<Boolean> stock){
            return ScopedSwipe.pressDispatch(i,((SkillStorage)(Object)this).getOwner(),key,mode,()->stock.call(i,key,mode));
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",target=READ))
        private Object aci$rejectForeignPress(Changeable<?> change,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedSwipe.pressSelection(requested,((SkillStorage)(Object)this).getOwner(),stock.call(change));
        }
        @WrapMethod(method=DISPATCH)
        private void aci$enterOriginalRelease(ManasSkillInstance i,int key,int mode,boolean skip,Operation<Void> stock){
            ScopedSwipe.releaseDispatch(i,((SkillStorage)(Object)this).getOwner(),key,mode,skip,()->stock.call(i,key,mode,skip));
        }
        @WrapOperation(method=DISPATCH,require=1,at=@At(value="INVOKE",target=READ,ordinal=0))
        private Object aci$rejectForeignRelease(Changeable<?> change,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedSwipe.releaseSelection(requested,((SkillStorage)(Object)this).getOwner(),stock.call(change));
        }
        @WrapOperation(method=DISPATCH,require=1,at=@At(value="INVOKE",target=I+"removeAttributeModifiers("+L+"I)V"))
        private void aci$noForeignReleaseAttributeCleanup(ManasSkillInstance current,LivingEntity caster,int mode,
                Operation<Void> stock,ManasSkillInstance requested){
            if(ScopedSwipe.releaseCleanup(requested,current,caster,mode))stock.call(current,caster,mode);
        }
    }
}
