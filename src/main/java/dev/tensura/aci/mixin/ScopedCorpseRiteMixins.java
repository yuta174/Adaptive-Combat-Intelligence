package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCorpseRites;
import com.mojang.datafixers.util.Pair;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.manascore.skill.api.*;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;

public final class ScopedCorpseRiteMixins {
    private static final String W="Lnet/minecraft/server/level/ServerLevel;",L="Lnet/minecraft/world/entity/LivingEntity;",
        E="Lnet/minecraft/world/entity/Entity;",M="Lnet/minecraft/world/entity/Mob;",V="Lnet/minecraft/world/phys/Vec3;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",A="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",H="Lnet/minecraft/core/Holder;",
        G="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire",
        C=G+"$Corpse;",N=G+";",
        TOMB="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;",
        NEAR=N+"corpsesNear("+W+V+"DI)Ljava/util/List;",
        ENEMY="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear("+W+L+V+"DZ)Ljava/util/List;",
        SPEND=N+"spendSouls("+L+")D",CD=I+"setCoolDown(II)V",STRIKE="strike("+L+D+"F)V";
    @Pseudo @Mixin(targets=ScopedCorpseRites.PKG+"AbstractGrimoireMagic",remap=false)
    abstract static class Input {
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedCorpseRites.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;"
                +L+"Lnet/minecraft/nbt/CompoundTag;F"+V+I+"ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"),require=1)
        private MagicCircle aci$circle(float s,int t,MagicCircleVariant kind,LivingEntity a,CompoundTag tag,float x,Vec3 pos,ManasSkillInstance i,int mode,
            Pair<?,?> bill,Operation<MagicCircle> stock){
            return ScopedCorpseRites.show(a,i)?stock.call(s,t,kind,a,tag,x,pos,i,mode,bill):null;
        }
    }
    @Pseudo @Mixin(targets=ScopedCorpseRites.BLOOM_CLASS,remap=false)
    abstract static class Bloom implements ScopedCorpseRites.Woven {
        @WrapOperation(method={"ready","cast"},at=@At(value="INVOKE",target=NEAR),require=2)
        private List<Grimoire.Corpse> aci$ownCorpse(ServerLevel w,Vec3 p,double radius,int seconds,Operation<List<Grimoire.Corpse>> stock){
            return ScopedCorpseRites.select(w,p,radius,seconds,()->stock.call(w,p,radius,seconds));
        }
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=M+"discard()V"),require=1)
        private void aci$noOtherThrall(Mob p,Operation<Void> stock){ScopedCorpseRites.rejectThrallDiscard(p,()->stock.call(p));}
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=SPEND),require=1)
        private double aci$zeroSouls(LivingEntity a,Operation<Double> stock){return ScopedCorpseRites.souls(a,()->stock.call(a));}
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=CD),require=1)
        private void aci$cd(ManasSkillInstance i,int n,int m,Operation<Void> stock){ScopedCorpseRites.cooldown(i,n,m,()->stock.call(i,n,m));}
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=ENEMY),require=1)
        private List<LivingEntity> aci$original(ServerLevel w,LivingEntity a,Vec3 p,double r,boolean los,Operation<List<LivingEntity>> stock){
            return ScopedCorpseRites.bloomTargets(w,a,p,r,los,()->stock.call(w,a,p,r,los));
        }
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=TOMB+STRIKE),require=1)
        private void aci$strike(LivingEntity t,DamageSource d,float n,Operation<Void> stock){
            ScopedCorpseRites.bloomHit(t,d,n,()->stock.call(t,d,n));
        }
    }
    @Pseudo @Mixin(targets=ScopedCorpseRites.RAISE_CLASS,remap=false)
    abstract static class Raise implements ScopedCorpseRites.Woven {
        @WrapOperation(method={"ready","cast"},at=@At(value="INVOKE",target=NEAR),require=2)
        private List<Grimoire.Corpse> aci$ownCorpse(ServerLevel w,Vec3 p,double radius,int seconds,Operation<List<Grimoire.Corpse>> stock){
            return ScopedCorpseRites.select(w,p,radius,seconds,()->stock.call(w,p,radius,seconds));
        }
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=SPEND),require=1)
        private double aci$zeroSouls(LivingEntity a,Operation<Double> stock){return ScopedCorpseRites.souls(a,()->stock.call(a));}
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=CD),require=1)
        private void aci$cd(ManasSkillInstance i,int n,int m,Operation<Void> stock){ScopedCorpseRites.cooldown(i,n,m,()->stock.call(i,n,m));}
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=N+"raise("+W+L+C+"I"+A+"I)Z"),require=1)
        private boolean aci$boundRaise(ServerLevel w,LivingEntity a,Grimoire.Corpse c,int ticks,ManasSkill m,int n,Operation<Boolean> stock){
            return ScopedCorpseRites.raise(w,a,c,ticks,m,n,()->stock.call(w,a,c,ticks,m,n));
        }
    }
    @Pseudo @Mixin(targets=ScopedCorpseRites.CORE,remap=false)
    abstract static class Corpse {
        @WrapOperation(method="onDeath",at=@At(value="INVOKE",target="Ljava/util/ArrayDeque;addLast(Ljava/lang/Object;)V"),require=1)
        private static void aci$observe(ArrayDeque<?> corpses,Object row,Operation<Void> stock,LivingDeathEvent e){
            ScopedCorpseRites.observed(corpses,row,e,()->stock.call(corpses,row));
        }
        @WrapMethod(method="consume")
        private static void aci$consume(Grimoire.Corpse c,Operation<Void> stock){ScopedCorpseRites.consume(c,()->stock.call(c));}
        @WrapOperation(method="raise",at=@At(value="INVOKE",target=W+"addFreshEntityWithPassengers("+E+")V"),require=1)
        private static void aci$insert(ServerLevel w,Entity p,Operation<Void> stock){
            ScopedCorpseRites.insert(w,p,()->stock.call(w,p));
        }
        @WrapOperation(method="raise",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/compat/tensura/LegacySkillHelper;checkThenAddEffectSource("+L+L+H+"II)V"),require=1)
        private static void aci$mind(LivingEntity p,LivingEntity a,Holder<MobEffect> h,int n,int amp,Operation<Void> stock){
            ScopedCorpseRites.mind(p,a,h,n,amp,()->stock.call(p,a,h,n,amp));
        }
        @WrapMethod(method="onEntityTick")
        private static void aci$eachThrall(EntityTickEvent.Post e,Operation<Void> stock){
            ScopedCorpseRites.thrallTick(e.getEntity(),()->stock.call(e));
        }
        @WrapOperation(method="onEntityTick",at=@At(value="INVOKE",target=ENEMY),require=1)
        private static List<LivingEntity> aci$realTarget(ServerLevel w,LivingEntity a,Vec3 p,double r,boolean los,Operation<List<LivingEntity>> stock){
            return ScopedCorpseRites.bodyTargets(w,a,p,r,los,()->stock.call(w,a,p,r,los));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.compat.tensura.TensuraGameplayCompat",remap=false)
    abstract static class Mind {
        @WrapOperation(method="checkThenAddEffectSource("+L+L+H+"IIZZZZ)V",at=@At(value="INVOKE",
            target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;"+E+")Z"),require=1)
        private static boolean aci$ownedEffect(LivingEntity t,MobEffectInstance fx,Entity a,Operation<Boolean> stock){
            return ScopedCorpseRites.installMind(t,fx,a,()->stock.call(t,fx,a));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.greattomb.GreatTomb",remap=false)
    abstract static class Tomb {
        @WrapOperation(method=STRIKE,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD),require=1)
        private static void aci$reset(LivingEntity t,int n,Operation<Void> stock,LivingEntity original,DamageSource d,float a){
            if(ScopedCorpseRites.reset(t,n,d))stock.call(t,n);
        }
        @WrapOperation(method=STRIKE,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private static boolean aci$hurt(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedCorpseRites.bloomDamage(t,d,n,()->stock.call(t,d,n));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    abstract static class FinalDeath {
        @WrapOperation(method="tickDeath",at=@At(value="INVOKE",target=L+"remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"),require=1)
        private void aci$confirmedLivingDeath(LivingEntity t,Entity.RemovalReason r,Operation<Void> stock){
            ScopedCorpseRites.finalized(t,r,()->stock.call(t,r));
        }
        @WrapMethod(method="dropAllDeathLoot")
        private void aci$withoutRepeatRewards(ServerLevel w,DamageSource d,Operation<Void> stock){
            if(!ScopedCorpseRites.marked((LivingEntity)(Object)this))stock.call(w,d);
        }
    }
    @Mixin(value=Entity.class,remap=false)
    abstract static class Save {
        @WrapMethod(method={"save","saveAsPassenger"})
        private boolean aci$transient(CompoundTag nbt,Operation<Boolean> stock){
            return !ScopedCorpseRites.marked((Entity)(Object)this)&&stock.call(nbt);
        }
    }
    @Mixin(value=Mob.class,remap=false)
    abstract static class Contact {
        @WrapOperation(method="doHurtTarget",at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"),require=1)
        private boolean aci$melee(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedCorpseRites.melee((Mob)(Object)this,t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="doHurtTarget",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"),require=1)
        private void aci$nativeMeleeImpulse(LivingEntity t,double strength,double x,double z,Operation<Void> stock){
            ScopedCorpseRites.meleeImpulse((Mob)(Object)this,t,()->stock.call(t,strength,x,z));
        }
        @WrapOperation(method="setTarget",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/entity/living/LivingChangeTargetEvent;getNewAboutToBeSetTarget()Lnet/minecraft/world/entity/LivingEntity;"),require=1)
        private LivingEntity aci$onlyActualOriginalTarget(LivingChangeTargetEvent e,Operation<LivingEntity> stock){
            return ScopedCorpseRites.targetCommit((Mob)(Object)this,stock.call(e));
        }
    }
    @Mixin(value=TargetGoal.class,remap=false)
    interface Goal { @Accessor("mob") Mob aci$actor(); }
    @Mixin(value=HurtByTargetGoal.class,remap=false)
    abstract static class NoSpread {
        @WrapOperation(method="start",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/goal/target/HurtByTargetGoal;alertOthers()V"),require=1)
        private void aci$neverAlertOtherMobs(HurtByTargetGoal goal,Operation<Void> stock){
            if(!ScopedCorpseRites.marked(((Goal)(Object)goal).aci$actor()))stock.call(goal);
        }
    }
    private ScopedCorpseRiteMixins(){}
}
