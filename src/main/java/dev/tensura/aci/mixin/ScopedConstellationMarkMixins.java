package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.architectury.event.EventResult;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedConstellationMark;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedConstellationMarkMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;", E="Lnet/minecraft/world/entity/Entity;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;", World="Lnet/minecraft/server/level/ServerLevel;",
        DS="Lnet/minecraft/world/damagesource/DamageSource;",
        ST="Lcom/github/hvnbael/trnightmare/ability/magic/space/star/StellarMagic;",
        Split="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;",
        Helper="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;",
        HELD="onHeld("+I+L+"II)Z", RELEASE="onRelease("+I+L+"III)V",
        DETONATE="detonate("+World+L+DS+"F)I", SPLIT="hurt("+L+DS+"FFZ)Z",
        PAIR="hurtDouble("+E+DS+"F"+DS+"F)Z", DEEP="directSpiritualHurt("+L+E+DS+"FF)Z",
        C="Lio/github/manasmods/manascore/network/api/util/Changeable;", EVT="Lio/github/manasmods/manascore/skill/api/SkillEvents$",
        OUT="Ldev/architectury/event/EventResult;", START="startHoldSkill("+I+"II)Z", END="handleSkillRelease("+I+"IIZ)V";

    @Pseudo @Mixin(targets=ScopedConstellationMark.TYPE,remap=false)
    abstract static class Spell implements ScopedConstellationMark.Woven {
        @WrapMethod(method=HELD)
        private boolean aci$ownedMode(ManasSkillInstance i,LivingEntity a,int n,int m,Operation<Boolean> stock){
            return ScopedConstellationMark.heldInput(a,i,n,m)&&stock.call(i,a,n,m);
        }
        @WrapOperation(method={HELD,RELEASE},require=2,at=@At(value="INVOKE",target=
            I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$onlyOwnNativeDetonationMarker(ManasSkillInstance i,Operation<CompoundTag> stock,
            ManasSkillInstance original,LivingEntity a){
            return ScopedConstellationMark.privateBit(i,a,()->stock.call(i));
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=ST+"aimedEnemy("+L+"D)"+L))
        private LivingEntity aci$actualOriginal(LivingEntity a,double range,Operation<LivingEntity> stock){
            return ScopedConstellationMark.aimed(a,range,()->stock.call(a,range));
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$genuineDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedConstellationMark.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=ST+"mark("+World+L+L+"J)I"))
        private int aci$genuineMark(ServerLevel w,LivingEntity a,LivingEntity t,long seed,Operation<Integer> stock){
            return ScopedConstellationMark.mark(w,a,t,()->stock.call(w,a,t,seed));
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=ST+DETONATE))
        private int aci$genuineBurst(ServerLevel w,LivingEntity a,DamageSource d,float n,Operation<Integer> stock){
            return ScopedConstellationMark.detonate(w,a,d,n,()->stock.call(w,a,d,n));
        }
    }

    @Pseudo @Mixin(targets=ScopedConstellationMark.RUNTIME,remap=false)
    public interface Maps {
        @Accessor("MARKS") static Map<UUID,Map<Integer,Object>> aci$constellationMarks(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedConstellationMark.RUNTIME+"$MarkSet",remap=false)
    abstract static class Row implements ScopedConstellationMark.Mark {
        @Accessor("target") public abstract LivingEntity aci$constellationTarget();
        @Accessor("casterId") public abstract int aci$constellationOwnerId();
        @Accessor("expiries") public abstract ArrayDeque<Long> aci$constellationExpiry();
    }

    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class ManasInput {
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",target=EVT+"SkillActivationEvent;activateSkill("+C+L+"II)"+OUT))
        private EventResult aci$actualActivation(SkillEvents.SkillActivationEvent event,Changeable<ManasSkillInstance> i,
            LivingEntity a,int k,int m,Operation<EventResult> stock){
            return ScopedConstellationMark.permission(i,a,k,m,null,()->stock.call(event,i,a,k,m));
        }
        @WrapOperation(method=END,require=1,at=@At(value="INVOKE",target=EVT+"SkillReleaseEvent;releaseSkill("+C+L+"II"+C+")"+OUT))
        private EventResult aci$actualReleaseVeto(SkillEvents.SkillReleaseEvent event,Changeable<ManasSkillInstance> i,
            LivingEntity a,int k,int m,Changeable<Integer> age,Operation<EventResult> stock){
            return ScopedConstellationMark.permission(i,a,k,m,age,()->stock.call(event,i,a,k,m,age));
        }
        @WrapOperation(method={START,END},require=2,at=@At(value="INVOKE",target=I+"canActivateSkill("+L+"I)Z"))
        private boolean aci$onlyApprovedIdentity(ManasSkillInstance i,LivingEntity a,int m,Operation<Boolean> stock){
            return ScopedConstellationMark.activation(i,a,m,()->stock.call(i,a,m));
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+"Lio/github/manasmods/manascore/skill/api/ManasSkill;II)V"))
        private void aci$exactEnrollment(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            ScopedConstellationMark.enroll(a,skill,k,m,()->stock.call(a,skill,m,k));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract static class ActualManas {
        @WrapMethod(method="onPressed("+L+"II)V")
        private void aci$actualNativePress(LivingEntity a,int k,int m,Operation<Void> stock){
            ScopedConstellationMark.input(a,(ManasSkillInstance)(Object)this,0,k,m,false,()->stock.call(a,k,m));
        }
        @WrapMethod(method="onRelease("+L+"III)V")
        private void aci$actualNativeRelease(LivingEntity a,int n,int k,int m,Operation<Void> stock){
            ScopedConstellationMark.input(a,(ManasSkillInstance)(Object)this,n,k,m,true,()->stock.call(a,n,k,m));
        }
    }

    @Pseudo @Mixin(targets=ScopedConstellationMark.RUNTIME,remap=false)
    abstract static class Runtime {
        @WrapOperation(method=DETONATE,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$onlyOwnGeneration(Map<?,?> map,Object key,Operation<Object> stock){
            return ScopedConstellationMark.remove(map,key,()->stock.call(map,key));
        }
        @WrapOperation(method=DETONATE,require=1,at=@At(value="INVOKE",target=Split+"hurt("+L+DS+"FZ)Z"))
        private static boolean aci$ownActualOriginalDamage(LivingEntity t,DamageSource d,float n,boolean reset,Operation<Boolean> stock){
            return ScopedConstellationMark.startDamage(t,d,n,reset,()->stock.call(t,d,n,reset));
        }
    }

    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
    abstract static class SplitHit {
        @WrapOperation(method=SPLIT,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"))
        private static void aci$firstNativeIFrames(LivingEntity t,int n,Operation<Void> stock,
            LivingEntity selected,DamageSource raw,float total,float ratio,boolean reset){
            if(ScopedConstellationMark.splitReset(t,n,raw))stock.call(t,n);
        }
        @WrapOperation(method=SPLIT,require=3,at=@At(value="INVOKE",target=L+"hurt("+DS+"F)Z"))
        private static boolean aci$declineUnexpectedFallback(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock,
            LivingEntity selected,DamageSource raw,float total,float ratio,boolean reset){
            return ScopedConstellationMark.directFallback(raw)&&stock.call(t,d,n);
        }
        @WrapOperation(method=SPLIT,require=1,at=@At(value="INVOKE",target=Helper+PAIR))
        private static boolean aci$wholeOriginalSplit(Entity t,DamageSource first,float x,DamageSource second,float y,Operation<Boolean> stock){
            return ScopedConstellationMark.doubleDamage(t,first,x,second,y,()->stock.call(t,first,x,second,y));
        }
    }

    @Mixin(value=Entity.class,remap=false)
    abstract static class Shift {
        @WrapMethod(method="setShiftKeyDown(Z)V")
        private void aci$exactOriginalCrouch(boolean value,Operation<Void> stock){
            ScopedConstellationMark.shift((Entity)(Object)this,value,()->stock.call(value));
        }
    }

    @Mixin(value=TensuraDamageHelper.class,remap=false)
    abstract static class Pair {
        @WrapMethod(method=DEEP)
        private static boolean aci$sameComponentDeepFrame(LivingEntity t,Entity a,DamageSource raw,float damage,float roll,Operation<Boolean> stock){
            return ScopedConstellationMark.spiritFrame(t,a,raw,()->stock.call(t,a,raw,damage,roll));
        }
        @WrapOperation(method=PAIR,require=3,at=@At(value="INVOKE",target=E+"hurt("+DS+"F)Z"))
        private static boolean aci$genuineTwoComponents(Entity t,DamageSource d,float n,Operation<Boolean> stock,
            Entity chosen,DamageSource a,float x,DamageSource b,float y){
            return ScopedConstellationMark.half(t,d,n,a,b,()->stock.call(t,d,n));
        }
        @WrapOperation(method=PAIR,require=2,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"invulnerableTime:I"))
        private static void aci$actualPairIFrames(Entity t,int n,Operation<Void> stock,
            Entity chosen,DamageSource a,float x,DamageSource b,float y){
            if(ScopedConstellationMark.iframe(t,n,a,b))stock.call(t,n);
        }
        @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/ep/IExistence;setSpiritualHealth(D)V"))
        private static void aci$exactLateSpirit(IExistence e,double n,Operation<Void> stock,
            LivingEntity t,Entity a,DamageSource d,float damage,float roll,
            @Local(index=8) DamageSource actual,@Local(index=11) Changeable<?> finalSource,@Local(index=10) Changeable<?> finalAmount){
            ScopedConstellationMark.spiritualValue(e,n,t,a,d,actual,finalSource,finalAmount,()->stock.call(e,n));
        }
        @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/damagesource/CombatTracker;recordDamage("+DS+"F)V"))
        private static void aci$noUnexpectedLethalBranch(CombatTracker c,DamageSource d,float n,Operation<Void> stock,
            LivingEntity recipient,Entity a,DamageSource raw,float damage,float roll){
            if(ScopedConstellationMark.spiritualLethal(raw))stock.call(c,d,n);
            else throw ScopedConstellationMark.rejectSpiritualLethal();
        }
    }

    private ScopedConstellationMarkMixins(){}
}
