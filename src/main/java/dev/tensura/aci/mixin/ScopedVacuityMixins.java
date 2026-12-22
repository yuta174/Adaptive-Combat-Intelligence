package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedVacuity;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedVacuityMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;", E="Lnet/minecraft/world/effect/MobEffectInstance;",
        H="Lnet/minecraft/core/Holder;", W="Lnet/minecraft/server/level/ServerLevel;",
        PRESS="onPressed("+I+L+"II)V";
    @Mixin(value=Witch.class,remap=false)
    abstract static class NativeDrink {
        @WrapMethod(method="aiStep()V")
        private void aci$obtainOnlyTheActualStockPotion(Operation<Void> stock){
            ScopedVacuity.witchTick((Witch)(Object)this,()->stock.call());
        }
        @WrapOperation(method="aiStep()V",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/item/alchemy/PotionContents;forEachEffect(Ljava/util/function/Consumer;)V"))
        private void aci$carryNativeSwiftness(PotionContents contents,Consumer<MobEffectInstance> apply,Operation<Void> stock){
            ScopedVacuity.vanillaDrink((Witch)(Object)this,contents,apply,c->stock.call(contents,c));
        }
    }
    @Mixin(value=MobEffectInstance.class,remap=false)
    public interface EffectState extends ScopedVacuity.BufferState {
        @Override @Accessor("hiddenEffect") MobEffectInstance aci$vacuityHidden();
    }
    @Mixin(value=LivingEntity.class,remap=false)
    abstract static class ExactRemove {
        @WrapMethod(method="removeEffect("+H+")Z")
        private boolean aci$onlyOneOriginalCall(Holder<MobEffect> h,Operation<Boolean> stock){
            return ScopedVacuity.remove((LivingEntity)(Object)this,h,()->stock.call(h));
        }
        @WrapOperation(method="removeEffect("+H+")Z",require=1,at=@At(value="INVOKE",target=L+"removeEffectNoUpdate("+H+")"+E))
        private MobEffectInstance aci$realRemovalAfterNativeVeto(LivingEntity t,Holder<MobEffect> h,Operation<MobEffectInstance> stock){
            return ScopedVacuity.removeCommit(t,h,()->stock.call(t,h));
        }
    }
    @Pseudo @Mixin(targets=ScopedVacuity.TYPE,remap=false)
    abstract static class Input implements ScopedVacuity.Woven {
        @WrapMethod(method=PRESS)
        private void aci$exactNativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            if(ScopedVacuity.enter(i,a,key,mode))stock.call(i,a,key,mode);
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
        private LivingEntity aci$nativeOriginalRay(LivingEntity a,double r,boolean b,Operation<LivingEntity> stock){
            return ScopedVacuity.ray(a,r,b,()->stock.call(a,r,b));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$nativeDebit(LivingEntity a,ManasSkillInstance i,int n,Operation<Boolean> stock){
            return ScopedVacuity.payment(a,i,n,()->stock.call(a,i,n));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target="Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"))
        private void aci$nativeBeneficialList(List<Holder<MobEffect>> list,Consumer<? super Holder<MobEffect>> cb,Operation<Void> stock,
                 ManasSkillInstance i,LivingEntity a){
            ScopedVacuity.authoredRoster(list,cb,a,c->stock.call(list,c));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=W+
            "sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
        private int aci$nativeParticles(ServerLevel w,ParticleOptions options,double x,double y,double z,int n,double a,double b,double c,
                 double speed,Operation<Integer> stock,ManasSkillInstance i,LivingEntity caster){
            return ScopedVacuity.cue(caster)?stock.call(w,options,x,y,z,n,a,b,c,speed):0;
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=W+
            "playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
        private void aci$nativeSound(ServerLevel w,Player p,double x,double y,double z,SoundEvent sound,SoundSource source,
                 float volume,float pitch,Operation<Void> stock,ManasSkillInstance i,LivingEntity caster){
            if(ScopedVacuity.cue(caster))stock.call(w,p,x,y,z,sound,source,volume,pitch);
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+")V"))
        private void aci$nativeMerit(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedVacuity.mastery(i,a,()->stock.call(i,a));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$nativeCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock,ManasSkillInstance parent,LivingEntity a){
            ScopedVacuity.cooldown(i,cd,mode,a,()->stock.call(i,cd,mode));
        }
    }
    private ScopedVacuityMixins(){}
}
