package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.merlin.MerlinProjectionEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedExterminateRay;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedExterminateRayMixins {
    private static final String H="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinMagicHelper;";
    private static final String P="Lcom/github/hvnbael/trnightmare/entity/merlin/MerlinProjectionEntity;";
    @Pseudo
    @Mixin(targets=ScopedExterminateRay.PREFIX+"ExterminateRayMagic",remap=false)
    public abstract static class Skill implements ScopedExterminateRay.Woven {
        @WrapMethod(method="onPressed")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
            ScopedExterminateRay.nativePress(i,a,key,mode,()->original.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int age,int mode,Operation<Boolean> original){
            return ScopedExterminateRay.nativeHold(i,a,age,mode,()->original.call(i,a,age,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Operation<Void> original){
            ScopedExterminateRay.nativeRelease(i,a,age,key,mode,()->original.call(i,a,age,key,mode));
        }
        @WrapMethod(method="stop")
        private void aci$stop(ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> original){
            ScopedExterminateRay.stop(i,a,mode,()->original.call(i,a,mode));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=H+"pay(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;D)Z"))
        private boolean aci$drain(LivingEntity a,ManasSkillInstance i,double amount,Operation<Boolean> original){
            return ScopedExterminateRay.debit(a,i,amount,false,()->original.call(a,i,amount));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=P+"of(Lnet/minecraft/world/entity/LivingEntity;)"+P))
        private MerlinProjectionEntity aci$noNewProjection(LivingEntity a,Operation<MerlinProjectionEntity> original){
            return ScopedExterminateRay.projection(a,()->original.call(a));
        }
        @WrapOperation(method="beam",at=@At(value="INVOKE",target=H+"beamEnd(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;"))
        private Vec3 aci$line(ServerLevel w,Entity body,Vec3 from,Vec3 dir,double distance,Operation<Vec3> original){
            return ScopedExterminateRay.beamEnd(w,body,from,dir,distance,()->original.call(w,body,from,dir,distance));
        }
        @WrapOperation(method="beam",at=@At(value="INVOKE",target=H+"lineTargets(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
        private List<LivingEntity> aci$list(ServerLevel w,LivingEntity a,Vec3 from,Vec3 end,double radius,Operation<List<LivingEntity>> original){
            return ScopedExterminateRay.recipients(w,a,from,end,radius,()->original.call(w,a,from,end,radius));
        }
        @WrapOperation(method="beam",at=@At(value="INVOKE",target=H+"hurtPure(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)Z"))
        private boolean aci$pulse(Magic spell,ManasSkillInstance i,LivingEntity a,LivingEntity t,float n,Operation<Boolean> original){
            return ScopedExterminateRay.pulse(spell,i,a,t,n,()->original.call(spell,i,a,t,n));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    public abstract static class Serialize {
        @WrapOperation(method="serialize",at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;copy()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$transientOwnedChannel(CompoundTag live,Operation<CompoundTag> original){
            return ScopedExterminateRay.serialize((ManasSkillInstance)(Object)this,live,()->original.call(live));
        }
    }
    @Pseudo
    @Mixin(targets=ScopedExterminateRay.PREFIX+"MerlinMagicHelper",remap=false)
    public abstract static class Pure {
        @WrapOperation(method="hurtPure",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
        private static void aci$reset(LivingEntity t,int n,Operation<Void> original,Magic spell,ManasSkillInstance i,LivingEntity caster){
            ScopedExterminateRay.iframe(caster,t,n,()->original.call(t,n));
        }
        @WrapOperation(method="hurtPure",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$commit(LivingEntity t,DamageSource d,float n,Operation<Boolean> original,
                                         Magic spell,ManasSkillInstance i,LivingEntity caster){
            return ScopedExterminateRay.hurt(caster,t,d,n,()->original.call(t,d,n));
        }
    }
}
