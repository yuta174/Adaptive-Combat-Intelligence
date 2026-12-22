package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.github.hvnbael.trnightmare.entity.explosion.StickyChargeEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedStickyCharge;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedStickyChargeMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        MANAS="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        W="Lnet/minecraft/server/level/ServerLevel;",LV="Lnet/minecraft/world/level/Level;",
        V="Lnet/minecraft/world/phys/Vec3;",A="Lnet/minecraft/world/phys/AABB;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",F="Ljava/util/function/Predicate;",
        BLASTS="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;",
        SPELL="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/StickyChargeMagic;",
        BODY="Lcom/github/hvnbael/trnightmare/entity/explosion/StickyChargeEntity;";
    @Pseudo @Mixin(targets=ScopedStickyCharge.TYPE,remap=false)
    abstract static class Spell implements ScopedStickyCharge.Woven {
        @WrapOperation(method={"onHeld","onRelease"},at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=2)
        private CompoundTag aci$ownedNativePressState(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedStickyCharge.privateTag(i,()->stock.call(i));
        }
        @WrapOperation(method={"onHeld","onRelease"},at=@At(value="INVOKE",target=SPELL+"charges("+W+"Ljava/util/UUID;)Ljava/util/List;"),require=2)
        private List<StickyChargeEntity> aci$actualWorldOwnedInventory(ServerLevel w,UUID owner,Operation<List<StickyChargeEntity>> stock){
            return ScopedStickyCharge.nativeCharges(w,owner,stock.call(w,owner));
        }
        @WrapMethod(method="onRelease")
        private void aci$exactFirstRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int m,Operation<Void> stock){
            ScopedStickyCharge.releaseInput(i,a,age,key,m,true,()->stock.call(i,a,age,key,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$oneStockDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedStickyCharge.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=BODY+"launch("+W+L+V+V+"FID)"+BODY),require=1)
        private StickyChargeEntity aci$nativeThrowable(ServerLevel w,LivingEntity a,Vec3 at,Vec3 v,float power,int life,double g,Operation<StickyChargeEntity> stock){
            return ScopedStickyCharge.nativeLaunch(w,a,at,v,power,life,g,()->stock.call(w,a,at,v,power,life,g));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private void aci$actualThrowCooldown(ManasSkillInstance i,int s,int m,Operation<Void> stock){
            ScopedStickyCharge.cooldown(i,s,m,()->stock.call(i,s,m));
        }
        @WrapMethod(method="detonate")
        private static void aci$ownedTwentyTickHeldDetonation(ServerLevel w,StickyChargeEntity b,Operation<Void> stock){
            ScopedStickyCharge.detonate(w,b,()->stock.call(w,b));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=BLASTS+"blast("+W+L+V+"DF"+D+"D"+F+")Ljava/util/List;"),require=1)
        private static List<LivingEntity> aci$realNativeOriginalBlast(ServerLevel w,LivingEntity a,Vec3 at,double r,float amount,DamageSource d,double force,Predicate<LivingEntity> predicate,Operation<List<LivingEntity>> stock){
            return ScopedStickyCharge.blast(w,a,at,r,amount,d,force,()->stock.call(w,a,at,r,amount,d,force,predicate));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=BLASTS+"terrain("+W+L+V+"DF)I"),require=1)
        private static int aci$noOwnedTerrain(ServerLevel w,LivingEntity a,Vec3 at,double r,float amount,Operation<Integer> stock,ServerLevel world,StickyChargeEntity b){
            return ScopedStickyCharge.terrain(b)?stock.call(w,a,at,r,amount):0;
        }
    }
    @Pseudo @Mixin(targets=ScopedStickyCharge.BODY,remap=false)
    abstract static class Shot implements ScopedStickyCharge.Shell {
        @Accessor("host") public abstract LivingEntity aci$host();
        @Accessor("hostOffset") public abstract Vec3 aci$offset();
        @Accessor("anchor") public abstract BlockPos aci$anchor();
        @Accessor("gravity") public abstract double aci$gravity();
        @WrapOperation(method="launch",at=@At(value="INVOKE",target=W+"addFreshEntity("+E+")Z"),require=1)
        private static boolean aci$genuineNativeInsertion(ServerLevel w,Entity e,Operation<Boolean> stock){
            return ScopedStickyCharge.insert(w,e,()->stock.call(w,e));
        }
        @WrapMethod(method="tick")
        private void aci$physicalOwnedBody(Operation<Void> stock){
            ScopedStickyCharge.tick((StickyChargeEntity)(Object)this,()->stock.call());
        }
        @WrapOperation(method="fly",at=@At(value="INVOKE",target=W+"clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"),require=1)
        private BlockHitResult aci$nativeBlockClip(ServerLevel w,ClipContext c,Operation<BlockHitResult> stock){
            return ScopedStickyCharge.clip((StickyChargeEntity)(Object)this,w,()->stock.call(w,c));
        }
        @WrapOperation(method="fly",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/projectile/ProjectileUtil;getEntityHitResult("+LV+E+V+V+A+F+")Lnet/minecraft/world/phys/EntityHitResult;"),require=1)
        private EntityHitResult aci$realCollisionAndForeignOcclusion(Level w,Entity b,Vec3 at,Vec3 to,AABB box,Predicate<? super Entity> p,Operation<EntityHitResult> stock){
            return ScopedStickyCharge.collide(w,b,at,to,box,()->stock.call(w,b,at,to,box,p));
        }
        @WrapOperation(method="fly",at=@At(value="INVOKE",target=BODY+"stickTo("+W+L+V+")V"),require=1)
        private void aci$exactOriginalLivingAttachment(StickyChargeEntity b,ServerLevel w,LivingEntity t,Vec3 at,Operation<Void> stock){
            ScopedStickyCharge.host(b,w,t,at,()->stock.call(b,w,t,at));
        }
        @WrapOperation(method="fly",at=@At(value="INVOKE",target=BODY+"stickTo("+W+"Lnet/minecraft/world/phys/BlockHitResult;)V"),require=1)
        private void aci$neverPromoteForeignBlockIntoDetonation(StickyChargeEntity b,ServerLevel w,BlockHitResult hit,Operation<Void> stock){
            if(ScopedStickyCharge.block(b))stock.call(b,w,hit);
        }
        @WrapOperation(method={"tick","fly","stickTo("+W+L+V+")V"},at=@At(value="INVOKE",target=BODY+"setPos(DDD)V"),require=3)
        private void aci$boundedStockBodyMovement(StickyChargeEntity b,double x,double y,double z,Operation<Void> stock){
            if(ScopedStickyCharge.position(b,x,y,z))stock.call(b,x,y,z);
        }
    }
    @Pseudo @Mixin(value=ExplosionBlasts.class,remap=false)
    abstract static class Damage {
        @WrapOperation(method="blast",at=@At(value="INVOKE",target=BLASTS+"hurt("+L+D+"F)Z"),require=1)
        private static boolean aci$boundOriginalPreResetAndHit(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedStickyCharge.hurt(t,d,amount,()->stock.call(t,d,amount));
        }
        @WrapOperation(method="blast",at=@At(value="INVOKE",target=BLASTS+"push("+L+V+"D)V"),require=1)
        private static void aci$nativeOriginalKnockback(LivingEntity t,Vec3 at,double force,Operation<Void> stock,ServerLevel w,LivingEntity a,Vec3 c,double radius,float damage,DamageSource d,double f,Predicate<LivingEntity> p){
            ScopedStickyCharge.nativePush(t,at,force,d,()->stock.call(t,at,force));
        }
        @WrapOperation(method="push",at=@At(value="INVOKE",target=L+"push(DDD)V"),require=1)
        private static void aci$preserveNativeWardenResistance(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            if(ScopedStickyCharge.push(t,x,y,z))stock.call(t,x,y,z);
        }
        @WrapOperation(method="push",at=@At(value="FIELD",target=L+"hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
        private static void aci$markOnlyOriginal(LivingEntity t,boolean mark,Operation<Void> stock){
            if(ScopedStickyCharge.mark(t,mark))stock.call(t,mark);
        }
    }
    @Mixin(value=Entity.class,remap=false)
    abstract static class Save {
        @WrapMethod(method={"save","saveAsPassenger"})
        private boolean aci$noPersistenceForPrivateAttachedCharge(CompoundTag tag,Operation<Boolean> stock){
            return !ScopedStickyCharge.owned((Entity)(Object)this)&&stock.call(tag);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Inputs {
        @WrapOperation(method={"startHoldSkill("+I+"II)Z","handleSkillRelease"},at=@At(value="INVOKE",target=I+"canActivateSkill("+L+"I)Z"),require=2)
        private boolean aci$neverEvaluateReplacement(ManasSkillInstance i,LivingEntity a,int m,Operation<Boolean> stock){
            return ScopedStickyCharge.canActivate(i,a,m,()->stock.call(i,a,m));
        }
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+MANAS+"II)V"),require=1)
        private void aci$genuineNewExactHeldRow(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            ScopedStickyCharge.register(a,skill,m,k,()->stock.call(a,skill,m,k));
        }
    }
    // SkillStorage already redirects both invocations in NativeInputMixin. Wrap the actual
    // native Manas instance methods after that dispatch instead of competing for instructions.
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract static class Instance {
        @WrapMethod(method="onPressed")
        private void aci$actualPressed(LivingEntity a,int key,int m,Operation<Void> stock){
            ScopedStickyCharge.pressed((ManasSkillInstance)(Object)this,a,key,m,()->stock.call(a,key,m));
        }
        @WrapMethod(method="onRelease")
        private void aci$actualRelease(LivingEntity a,int age,int key,int m,Operation<Void> stock){
            ScopedStickyCharge.releaseInput((ManasSkillInstance)(Object)this,a,age,key,m,false,()->stock.call(a,age,key,m));
        }
    }
}
