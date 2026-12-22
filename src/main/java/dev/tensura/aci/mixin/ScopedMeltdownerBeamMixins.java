package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMeltdownerBeam;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.Skill;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedMeltdownerBeamMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        M="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        S="Lio/github/manasmods/tensura/ability/skill/Skill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",W="Lnet/minecraft/server/level/ServerLevel;",
        E="Lnet/minecraft/world/entity/Entity;",D="Lnet/minecraft/world/damagesource/DamageSource;",
        V="Lnet/minecraft/world/phys/Vec3;",A="Lnet/minecraft/world/phys/AABB;",
        F="Ljava/util/function/Predicate;",
        FAMILY="Lcom/github/hvnbael/trnightmare/ability/skill/unique/meltdowner/Meltdowner;",
        PROGRESS="Lcom/github/hvnbael/trnightmare/ability/skill/unique/LevelFiveProgress;";
    @Pseudo @Mixin(targets={ScopedMeltdownerBeam.SKILL,ScopedMeltdownerBeam.LEVEL_FIVE},remap=false)
    abstract static class SkillMarker implements ScopedMeltdownerBeam.Woven {}
    @Pseudo @Mixin(targets=ScopedMeltdownerBeam.BEAMS+"$Shot",remap=false)
    abstract static class Shot implements ScopedMeltdownerBeam.ShotState {}
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract static class Press {
        @WrapMethod(method="onPressed")
        private void aci$afterExistingStorageRedirect(LivingEntity a,int k,int m,Operation<Void> stock){
            ScopedMeltdownerBeam.actualPress((ManasSkillInstance)(Object)this,a,k,m,()->stock.call(a,k,m));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class NoSyntheticHold {
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",target=I+"addHeldAttributeModifiers("+L+"I)V"),require=1)
        private void aci$ordinaryUnmasteredBeamHasNoHeldAttribute(ManasSkillInstance i,LivingEntity a,int m,Operation<Void> stock){
            if(!ScopedMeltdownerBeam.omitHold(a,i.getSkill(),m))stock.call(i,a,m);
        }
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+M+"II)V"),require=1)
        private void aci$ordinaryUnmasteredBeamNeedsNoEagerHold(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            if(!ScopedMeltdownerBeam.omitHold(a,skill,m))stock.call(a,skill,m,k);
        }
    }
    @Pseudo @Mixin(targets=ScopedMeltdownerBeam.BEAMS,remap=false)
    abstract static class Beam {
        @WrapOperation(method="beamPress",at=@At(value="INVOKE",target=FAMILY+"pay("+L+"D)Z"),require=1)
        private static boolean aci$exactPositiveNativeBill(LivingEntity a,double cost,Operation<Boolean> stock){
            return ScopedMeltdownerBeam.pay(a,cost,()->stock.call(a,cost));
        }
        @WrapOperation(method="fire",at=@At(value="INVOKE",target=W+"clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"),require=1)
        private static BlockHitResult aci$actualLoadedNativeClip(ServerLevel w,ClipContext context,Operation<BlockHitResult> stock,
            Skill s,ManasSkillInstance i,LivingEntity a,Vec3 start,Vec3 dir,@Coerce Object shot,boolean cards){
            return ScopedMeltdownerBeam.clip(w,()->stock.call(w,context),s,i,a,start,dir,shot,cards);
        }
        @WrapOperation(method="fire",at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;"+A+F+")Ljava/util/List;"),require=1)
        private static <T extends LivingEntity> List<T> aci$onlyAuthenticSoleOriginal(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock,
            Skill s,ManasSkillInstance i,LivingEntity a,Vec3 start,Vec3 dir,@Coerce Object shot,boolean cards){
            return ScopedMeltdownerBeam.roster(w,box,stock.call(w,type,box,p),s,i,a,shot,cards);
        }
        @WrapOperation(method="fire",at=@At(value="INVOKE",target=FAMILY+"strike("+S+I+L+L+"DIZ)Z"),require=1)
        private static boolean aci$fullNativeTwinDamage(Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity t,double amount,int m,boolean wall,Operation<Boolean> stock){
            return ScopedMeltdownerBeam.strike(s,i,a,t,amount,m,wall,()->stock.call(s,i,a,t,amount,m,wall));
        }
    }
    @Pseudo @Mixin(targets=ScopedMeltdownerBeam.FAMILY,remap=false)
    abstract static class Split {
        @WrapOperation(method="strike",at=@At(value="INVOKE",target=PROGRESS+"markAmbiguous("+L+")V"),require=2)
        private static void aci$exactScopedProgressMarker(LivingEntity target,Operation<Void> stock,
            Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity t,double amount,int m,boolean wall){
            ScopedMeltdownerBeam.mark(target,()->stock.call(target),i,a,m);
        }
        @WrapOperation(method="strike",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=2)
        private static void aci$exactOriginalIframeReset(LivingEntity t,int n,Operation<Void> stock,
            Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity target,double amount,int m,boolean wall){
            if(ScopedMeltdownerBeam.reset(t,n,i,a,m))stock.call(t,n);
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=2)
        private static boolean aci$rawLightAndDisintegration(LivingEntity t,DamageSource raw,float power,Operation<Boolean> stock,
            Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity target,double amount,int m,boolean wall){
            return ScopedMeltdownerBeam.hurt(t,raw,power,()->stock.call(t,raw,power),i,a,m);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.LevelFiveProgress",remap=false)
    abstract static class NativeMark {
        @WrapMethod(method="markAmbiguous")
        private static void aci$preserveIndependentSameTickMarks(LivingEntity a,Operation<Void> stock){
            ScopedMeltdownerBeam.markEntry(a,()->stock.call(a));
        }
    }
}
