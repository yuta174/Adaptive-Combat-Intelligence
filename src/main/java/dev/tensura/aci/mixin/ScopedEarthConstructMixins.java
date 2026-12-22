package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.misc.AnimateEarthMagic;
import com.github.hvnbael.trnightmare.ability.magic.misc.CoreOverchargeMagic;
import com.github.hvnbael.trnightmare.feature.golemancy.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedEarthConstructs;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;

public interface ScopedEarthConstructMixins {
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.misc.AnimateEarthMagic",remap=false)
    interface EarthAccess extends ScopedEarthConstructs.EarthSpot {
        @Override @Invoker("spot") BlockPos aci$earthSpot(ServerLevel w,LivingEntity a);
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.misc.AbstractGolemancyMagic",remap=false)
    abstract class Held {
        @WrapMethod(method="onHeld")
        private boolean aci$nativeHeld(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
            return ScopedEarthConstructs.nativeHold(i,a,ticks,mode,()->stock.call(i,a,ticks,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$nativeBill(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedEarthConstructs.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
        private MagicCircle aci$noCosmeticWrite(float s,int life,MagicCircleVariant v,LivingEntity a,CompoundTag tag,float offset,
              Vec3 pos,ManasSkillInstance i,int m,Pair<Double,Double> quote,Operation<MagicCircle> stock){
            return ScopedEarthConstructs.cosmetic(a)?null:stock.call(s,life,v,a,tag,offset,pos,i,m,quote);
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
        private void aci$nativeCooldown(ManasSkillInstance i,int secs,int m,Operation<Void> stock){
            ScopedEarthConstructs.cooldown(i,secs,m,()->stock.call(i,secs,m));
        }
    }
    @Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.magic.misc.AnimateEarthMagic","com.github.hvnbael.trnightmare.ability.magic.misc.CoreOverchargeMagic"},remap=false)
    abstract class Observe {
        @WrapMethod(method="perform")
        private Component aci$nativeCommit(ServerLevel w,LivingEntity a,ManasSkillInstance i,Operation<Component> stock){
            return ScopedEarthConstructs.observed(a,i,()->stock.call(w,a,i));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.misc.AnimateEarthMagic",remap=false)
    abstract class Factory {
        @WrapOperation(method={"problem","perform"},require=2,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/AnimateEarthMagic;spot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/core/BlockPos;"))
        private BlockPos aci$exactPaidSpot(AnimateEarthMagic spell,ServerLevel w,LivingEntity a,Operation<BlockPos> stock){
            return ScopedEarthConstructs.selected(w,a,()->stock.call(spell,w,a));
        }
        @WrapOperation(method="perform",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$realCap(ServerLevel w,Class<T> c,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedEarthConstructs.roster(w,()->stock.call(w,c,b,p));
        }
        @WrapOperation(method="perform",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/EarthGolemEntity;crumble(Lnet/minecraft/server/level/ServerLevel;)V"))
        private void aci$protectExisting(EarthGolemEntity p,ServerLevel w,Operation<Void> stock){
            ScopedEarthConstructs.crumbleResident(p,w,()->stock.call(p,w));
        }
        @WrapOperation(method="perform",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$oneBody(ServerLevel w,Entity p,Operation<Boolean> stock){
            return ScopedEarthConstructs.insertion(w,p,()->stock.call(w,p));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.misc.CoreOverchargeMagic",remap=false)
    abstract class Overcharge {
        @WrapOperation(method={"problem","perform"},require=2,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/GolemCommands;lookedAtConstruct(Lnet/minecraft/world/entity/LivingEntity;D)Lcom/github/hvnbael/trnightmare/feature/golemancy/AbstractConstructEntity;"))
        private AbstractConstructEntity aci$exactStockLook(LivingEntity a,double r,Operation<AbstractConstructEntity> stock){
            return ScopedEarthConstructs.chooseBoost(a,r,()->stock.call(a,r));
        }
        @WrapOperation(method="perform",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/AbstractConstructEntity;overcharge(I)Z"))
        private boolean aci$onePaidBuff(AbstractConstructEntity g,int duration,Operation<Boolean> stock){
            return ScopedEarthConstructs.boost(g,duration,()->stock.call(g,duration));
        }
    }

    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.misc.CommandGolemMagic",remap=false)
    abstract class Command {
        @WrapMethod(method="onHeld")
        private boolean aci$nativeCommandHold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
            return ScopedEarthConstructs.nativeHold(i,a,ticks,mode,()->stock.call(i,a,ticks,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$nativeCommandBill(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedEarthConstructs.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/GolemCommands;issue(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/Collection;Lcom/github/hvnbael/trnightmare/feature/golemancy/GolemMode;D)I"))
        private int aci$oneOwnedNativeOrder(LivingEntity a,Collection<AbstractConstructEntity> golems,GolemMode m,double reach,Operation<Integer> stock){
            return ScopedEarthConstructs.commandIssue(a,golems,m,reach,()->stock.call(a,golems,m,reach));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
        private void aci$nativeCommandCooldown(ManasSkillInstance i,int secs,int m,Operation<Void> stock){
            ScopedEarthConstructs.cooldown(i,secs,m,()->stock.call(i,secs,m));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.feature.golemancy.GolemCommands",remap=false)
    abstract class CommandWrite {
        @WrapOperation(method="attack",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/AbstractConstructEntity;commandAttack(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private static void aci$exactCommandAfterRefusal(AbstractConstructEntity p,LivingEntity t,Operation<Void> stock){
            ScopedEarthConstructs.commandTarget(p,t,()->stock.call(p,t));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.feature.golemancy.AbstractConstructEntity",remap=false)
    abstract class Body {
        @Inject(method="canAttack",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$referentOnly(LivingEntity t,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedEarthConstructs.attack((AbstractConstructEntity)(Object)this,t,false))ci.setReturnValue(false);
        }
        @Inject(method="doHurtTarget",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$lateBodyAttack(Entity t,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedEarthConstructs.attack((AbstractConstructEntity)(Object)this,t,true))ci.setReturnValue(false);
        }
        @Inject(method="teleportNear",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$stayLoaded(BlockPos pos,CallbackInfo ci){
            if(!ScopedEarthConstructs.teleport((AbstractConstructEntity)(Object)this))ci.cancel();
        }
        @WrapOperation(method="refreshOvercharge",require=2,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/AbstractConstructEntity;applyBoost(Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;Lnet/minecraft/resources/ResourceLocation;D)V"))
        private void aci$nativeAttributeCustody(AttributeInstance a,ResourceLocation id,double amt,Operation<Void> stock){
            ScopedEarthConstructs.modifiers((AbstractConstructEntity)(Object)this,a,id,amt,()->stock.call(a,id,amt));
        }
        @WrapOperation(method="tickOvercharge",require=1,at=@At(value="INVOKE",ordinal=1,
            target="Lnet/minecraft/network/syncher/SynchedEntityData;set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V"))
        private <T> void aci$nativeStallOnly(SynchedEntityData syn,EntityDataAccessor<T> k,T v,Operation<Void> stock){
            ScopedEarthConstructs.nativeStall((AbstractConstructEntity)(Object)this,v,()->stock.call(syn,k,v));
        }
        @WrapOperation(method="tickOvercharge",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/feature/golemancy/AbstractConstructEntity;setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$noForeignTargetClear(AbstractConstructEntity g,LivingEntity t,Operation<Void> stock){
            if(ScopedEarthConstructs.stallTarget(g,t))stock.call(g,t);
        }
        @WrapOperation(method="tickOvercharge",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"))
        private void aci$noForeignStop(PathNavigation n,Operation<Void> stock){
            if(ScopedEarthConstructs.stallTarget((AbstractConstructEntity)(Object)this,null))stock.call(n);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.feature.golemancy.EarthGolemEntity",remap=false)
    abstract class NativeLifetime {
        @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$bodyRetirement(CallbackInfo cb){
            if(!ScopedEarthConstructs.physical((EarthGolemEntity)(Object)this))cb.cancel();
        }
    }
    @Mixin(value=Mob.class,remap=false)
    abstract class NativeMelee {
        @WrapOperation(method="setTarget",require=1,at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/event/entity/living/LivingChangeTargetEvent;getNewAboutToBeSetTarget()Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$finalScopedTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event,Operation<LivingEntity> stock){
            return ScopedEarthConstructs.finalTarget((Mob)(Object)this,stock.call(event));
        }
        @WrapOperation(method="doHurtTarget",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$originalWrite(Entity t,DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedEarthConstructs.originalMelee((Mob)(Object)this,t,d,raw)&&stock.call(t,d,raw);
        }
        @WrapOperation(method="doHurtTarget",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
        private void aci$lateOriginalKnockback(LivingEntity t,double power,double x,double z,Operation<Void> stock){
            if(ScopedEarthConstructs.originalKnockback((Mob)(Object)this,t))stock.call(t,power,x,z);
        }
    }
}
