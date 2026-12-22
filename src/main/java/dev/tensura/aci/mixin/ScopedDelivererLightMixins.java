package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDelivererLight;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedDelivererLightMixins {
    private static final String P="com.github.hvnbael.trnightmare.ability.skill.unique.",
        L="Lnet/minecraft/world/entity/LivingEntity;", DS="Lnet/minecraft/world/damagesource/DamageSource;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;", K="Lio/github/manasmods/tensura/ability/skill/Skill;",
        D="Lcom/github/hvnbael/trnightmare/ability/skill/unique/deliverer/DelivererCombat;",
        LIGHT="light("+K+I+L+")V", READY="ready("+I+L+"I)Z", PRESS="onPressed("+I+L+"II)V",
        CLEAVE="cleave("+K+I+L+"DDII)Z", HIT="hit("+K+I+L+L+"DI)Z",
        CHROMAS="hit("+K+I+L+L+"Lnet/minecraft/resources/ResourceKey;DDI)Z", COST="isOutOfEnergy("+L+"DD)Z",
        GAIN="gainCoreflame("+I+L+"I)V", MARK="markCombat("+I+L+")V";
    @Pseudo @Mixin(targets={ScopedDelivererLight.IMPL,ScopedDelivererLight.PHAETHON_TYPE,ScopedDelivererLight.PROMETHEUS_TYPE},remap=false)
    static abstract class Input implements ScopedDelivererLight.Woven {
        @WrapMethod(method=PRESS)
        private void aci$onlyAuthorizedLightPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedDelivererLight.press(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
    }
    @Pseudo @Mixin(targets=P+"deliverer.DelivererCombat",remap=false)
    public interface Geometry {
        @Invoker("cleaveTargets") static List<LivingEntity> aci$nativeCleaveTargets(LivingEntity a,double range){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=P+"deliverer.DelivererCombat",remap=false)
    static abstract class Body {
        @WrapOperation(method=READY,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private static boolean aci$stockLightDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedDelivererLight.charge(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method=LIGHT,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private static void aci$nativeLightCd(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock,
                                              Skill owner,ManasSkillInstance input,LivingEntity a){
            ScopedDelivererLight.cooldown(i,seconds,mode,a,()->stock.call(i,seconds,mode));
        }
        @WrapOperation(method=LIGHT,at=@At(value="INVOKE",target=D+CLEAVE),require=1)
        private static boolean aci$stockFullLightCleave(Skill s,ManasSkillInstance i,LivingEntity a,double main,double splash,int m,int color,Operation<Boolean> stock){
            return ScopedDelivererLight.cleave(i,a,main,splash,m,()->stock.call(s,i,a,main,splash,m,color));
        }
        @WrapOperation(method=CLEAVE,at=@At(value="INVOKE",target=D+"cleaveTargets("+L+"D)Ljava/util/List;"),require=1)
        private static List<LivingEntity> aci$candidatesFromActualCleave(LivingEntity a,double range,Operation<List<LivingEntity>> stock){
            return ScopedDelivererLight.roster(a,range,()->stock.call(a,range));
        }
        @WrapOperation(method=CLEAVE,at=@At(value="INVOKE",ordinal=0,target=D+HIT),require=1)
        private static boolean aci$onlyOriginalLightHit(Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity t,double n,int m,Operation<Boolean> stock){
            return ScopedDelivererLight.first(i,a,t,n,m,()->stock.call(s,i,a,t,n,m));
        }
        @WrapOperation(method=CLEAVE,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
        private static <T extends Entity> List<T> aci$noNewSplashReceiver(Level w,Class<T> c,AABB b,Predicate<? super T> p,Operation<List<T>> stock,
                                                                         Skill s,ManasSkillInstance i,LivingEntity a){
            return ScopedDelivererLight.splash(w,b,a,()->stock.call(w,c,b,p));
        }
        @WrapOperation(method=LIGHT,at=@At(value="INVOKE",target=D+GAIN),require=1)
        private static void aci$nativeCoreflame(ManasSkillInstance i,LivingEntity a,int n,Operation<Void> stock){
            ScopedDelivererLight.progress(i,a,n,()->stock.call(i,a,n));
        }
        @WrapOperation(method=LIGHT,at=@At(value="INVOKE",target=K+"addMasteryPoint("+I+L+")V"),require=1)
        private static void aci$nativeLightMastery(Skill s,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedDelivererLight.mastery(i,a,()->stock.call(s,i,a));
        }
    }
    @Pseudo @Mixin(targets=P+"deliverer.DelivererRoad",remap=false)
    static abstract class NativeCombatMark {
        @WrapOperation(method=MARK,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putLong(Ljava/lang/String;J)V"),require=1)
        private static void aci$nativeCombatAt(CompoundTag t,String key,long n,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedDelivererLight.mark(t,key,n,i,a,()->stock.call(t,key,n));
        }
    }
    @Pseudo @Mixin(targets=P+"chromas.ChromasCombat",remap=false)
    static abstract class SharedStrike {
        @WrapMethod(method=CHROMAS)
        private static boolean aci$onlyExactNativeLightCaller(Skill s,ManasSkillInstance i,LivingEntity a,LivingEntity t,ResourceKey<DamageType> k,
                                                           double raw,double spirit,int mode,Operation<Boolean> stock){
            return ScopedDelivererLight.shared(i,a,t,k,raw,spirit,mode,()->stock.call(s,i,a,t,k,raw,spirit,mode));
        }
        @WrapOperation(method=CHROMAS,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=1)
        private static void aci$realLightNativeIframeWrite(LivingEntity t,int n,Operation<Void> stock,
                                                           Skill s,ManasSkillInstance i,LivingEntity a){
            ScopedDelivererLight.iframe(t,n,i,a,()->stock.call(t,n));
        }
        @WrapOperation(method=CHROMAS,at=@At(value="INVOKE",target=L+"hurt("+DS+"F)Z"),require=1)
        private static boolean aci$exactAttributedOriginal(LivingEntity t,DamageSource source,float n,Operation<Boolean> stock,
                                                             Skill s,ManasSkillInstance i,LivingEntity a){
            return ScopedDelivererLight.hurt(t,source,n,i,a,()->stock.call(t,source,n));
        }
    }
    @Mixin(value=EnergyHelper.class,remap=false)
    static abstract class Energy {
        private static final String XP="Lio/github/manasmods/tensura/storage/ep/IExistence;";
        @WrapOperation(method=COST,at=@At(value="INVOKE",target=XP+"setAura(D)V"),require=1)
        private static void aci$nativeUnspentLightAura(IExistence e,double n,Operation<Void> stock,LivingEntity a,double aura,double mp){
            ScopedDelivererLight.debit(a,e,n,false,aura,mp,()->stock.call(e,n));
        }
        @WrapOperation(method=COST,at=@At(value="INVOKE",target=XP+"setMagicule(D)V"),require=1)
        private static void aci$nativeLightMagicule(IExistence e,double n,Operation<Void> stock,LivingEntity a,double aura,double mp){
            ScopedDelivererLight.debit(a,e,n,true,aura,mp,()->stock.call(e,n));
        }
    }
    private ScopedDelivererLightMixins(){}
}
