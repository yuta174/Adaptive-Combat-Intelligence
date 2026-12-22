package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFireChantBeam;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedFireChantBeamMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String H="Lnet/minecraft/core/Holder;";
    private static final String R=L+"removeEffect("+H+")Z";
    private static final String C="Lcom/github/hvnbael/trnightmare/ability/magic/fire/NuclearCannonMagic;";
    @Pseudo @Mixin(targets=ScopedFireChantBeam.TYPE,remap=false)
    abstract static class Cannon implements ScopedFireChantBeam.SkillHook {
        @WrapMethod(method="onHeld")
        private boolean aci$held(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedFireChantBeam.nativeHeld(i,a,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$released(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedFireChantBeam.nativeRelease(i,a,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/NapalmBurstMagic;chant("+L+H+"I)V"))
        private void aci$actualCue(LivingEntity a,Holder<MobEffect> h,int amp,Operation<Void> stock){
            ScopedFireChantBeam.chant(a,h,amp,()->stock.call(a,h,amp));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=R))
        private boolean aci$retireCue(LivingEntity a,Holder<MobEffect> h,Operation<Boolean> stock){
            return ScopedFireChantBeam.removeCue(a,h,true,()->stock.call(a,h));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedFireChantBeam.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;"+L+"DDZZZ)Lnet/minecraft/world/entity/Entity;"))
        private Entity aci$target(Class<?> type,LivingEntity a,double reach,double padding,boolean x,boolean y,boolean z,Operation<Entity> stock){
            return ScopedFireChantBeam.selection(a,type,reach,padding,x,y,z,()->stock.call(type,a,reach,padding,x,y,z));
        }
        @WrapOperation(method="onRelease",require=3,at=@At(value="INVOKE",target=C+"hurt("+L+D+"F)V"))
        private void aci$component(LivingEntity t,DamageSource src,float raw,Operation<Void> stock){
            ScopedFireChantBeam.component(t,src,raw,()->stock.call(t,src,raw));
        }
        @WrapOperation(method="hurt",require=1,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD))
        private static void aci$iframe(LivingEntity t,int value,Operation<Void> stock){
            if(ScopedFireChantBeam.reset(t,value))stock.call(t,value);
        }
        @WrapOperation(method="hurt",require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private static boolean aci$nativeWrite(LivingEntity t,DamageSource src,float raw,Operation<Boolean> stock){
            return ScopedFireChantBeam.nativeHurt(t,src,raw,()->stock.call(t,src,raw));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=L+"igniteForSeconds(F)V"))
        private void aci$fire(LivingEntity t,float seconds,Operation<Void> stock){
            ScopedFireChantBeam.ignite(t,seconds,()->stock.call(t,seconds));
        }
    }
    @Pseudo @Mixin(targets=ScopedFireChantBeam.CHANT,remap=false)
    abstract static class Chant {
        @WrapOperation(method="chant",require=1,at=@At(value="INVOKE",target=R))
        private static boolean aci$replaceCue(LivingEntity a,Holder<MobEffect> h,Operation<Boolean> stock){
            return ScopedFireChantBeam.removeCue(a,h,false,()->stock.call(a,h));
        }
        @WrapOperation(method="chant",require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private static boolean aci$addCue(LivingEntity a,MobEffectInstance n,Operation<Boolean> stock){
            return ScopedFireChantBeam.chantWrite(a,n,()->stock.call(a,n));
        }
    }
    private ScopedFireChantBeamMixins(){}
}

