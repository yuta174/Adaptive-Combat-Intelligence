package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSunCleaver;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedSunCleaverMixins {
    @Pseudo
    @Mixin(targets=ScopedSunCleaver.TYPE,remap=false)
    public abstract static class Spell implements ScopedSunCleaver.Woven {
        @WrapMethod(method="sunCleaver")
        private void aci$enter(ManasSkillInstance i,LivingEntity a,int m,Operation<Void> original){
            ScopedSunCleaver.enter(i,a,m,()->original.call(i,a,m));
        }
        @WrapOperation(method="sunCleaver",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$original(LivingEntity a,double r,boolean p,Operation<LivingEntity> stock){
            return ScopedSunCleaver.select(a,r,p,()->stock.call(a,r,p));
        }
        @WrapOperation(method="sunCleaver",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedSunCleaver.bill(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="sunCleaver",at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$raw(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedSunCleaver.hurt(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="sunCleaver",at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putUUID(Ljava/lang/String;Ljava/util/UUID;)V"))
        private void aci$last(CompoundTag tag,String label,UUID id,Operation<Void> stock){
            ScopedSunCleaver.nativeMarker(tag,label,id,()->stock.call(tag,label,id));
        }
        @WrapOperation(method="onDamageEntity",at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putUUID(Ljava/lang/String;Ljava/util/UUID;)V"))
        private void aci$actualDamageMarker(CompoundTag tag,String label,UUID id,Operation<Void> stock,
                                            ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d){
            ScopedSunCleaver.damageMarker(tag,label,id,i,a,t,d,()->stock.call(tag,label,id));
        }
        @WrapOperation(method="sunCleaver",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/SkillHelper;knockBack(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)V"))
        private void aci$push(LivingEntity a,LivingEntity t,float force,Operation<Void> stock){
            ScopedSunCleaver.push(a,t,force,()->stock.call(a,t,force));
        }
    }
    @Mixin(LivingEntity.class)
    public abstract static class Motion {
        @WrapOperation(method="knockback(DDD)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
        private void aci$lateMovement(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedSunCleaver.motion(t,x,y,z,()->stock.call(t,x,y,z));
        }
    }
}
