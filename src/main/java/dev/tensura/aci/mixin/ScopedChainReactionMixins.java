package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedChainReaction;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import java.util.*;
import java.util.function.Predicate;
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
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedChainReactionMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        MANAS="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        W="Lnet/minecraft/server/level/ServerLevel;",LV="Lnet/minecraft/world/level/Level;",
        V="Lnet/minecraft/world/phys/Vec3;",A="Lnet/minecraft/world/phys/AABB;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",F="Ljava/util/function/Predicate;",
        BLASTS="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;",
        SPELL="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ChainReactionMagic;",
        ROW="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ChainReactionMagic$Cast;";
    @Pseudo @Mixin(targets=ScopedChainReaction.TYPE,remap=false)
    abstract static class Skill implements ScopedChainReaction.Woven {
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;"+L+"Lnet/minecraft/nbt/CompoundTag;F"+V+I+"ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"),require=1)
        private MagicCircle aci$noPrivateChantBody(float size,int time,MagicCircleVariant variant,LivingEntity a,CompoundTag tag,float speed,Vec3 pos,ManasSkillInstance i,int m,Pair<Double,Double> cost,Operation<MagicCircle> stock){
            return ScopedChainReaction.chantCircle(a,i,m)?stock.call(size,time,variant,a,tag,speed,pos,i,m,cost):null;
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=1)
        private CompoundTag aci$neverMakePersistentPrivateCircleTag(ManasSkillInstance i,Operation<CompoundTag> stock,ManasSkillInstance held,LivingEntity a,int age,int mode){
            return ScopedChainReaction.chantCircle(a,i,mode)?stock.call(i):new CompoundTag();
        }
        @WrapMethod(method="onRelease")
        private void aci$genuineProviderRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int m,Operation<Void> stock){
            ScopedChainReaction.releaseInput(i,a,age,key,m,true,()->stock.call(i,a,age,key,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$oneStockCharge(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedChainReaction.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private boolean aci$actualCastRecord(List<?> rows,Object row,Operation<Boolean> stock){
            return ScopedChainReaction.enqueue(rows,row,()->stock.call(rows,row));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private void aci$actualCooldown(ManasSkillInstance i,int seconds,int m,Operation<Void> stock){
            ScopedChainReaction.cooldown(i,seconds,m,()->stock.call(i,seconds,m));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=SPELL+"flyBomb("+ROW+")V"),require=1)
        private static void aci$ownFlight(@Coerce Object row,Operation<Void> stock){
            ScopedChainReaction.tick(row,true,()->stock.call(row));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=SPELL+"tickSparks("+ROW+")V"),require=1)
        private static void aci$ownSparks(@Coerce Object row,Operation<Void> stock){
            ScopedChainReaction.tick(row,false,()->stock.call(row));
        }
        @WrapOperation(method="flyBomb",at=@At(value="INVOKE",target=SPELL+"impact("+ROW+V+")V"),require=3)
        private static void aci$authenticContactOnly(@Coerce Object row,Vec3 at,Operation<Void> stock){
            ScopedChainReaction.impact(row,at,()->stock.call(row,at));
        }
        @WrapOperation(method={"impact","tickSparks"},at=@At(value="INVOKE",target=SPELL+"explode("+ROW+V+"DFJ)V"),require=2)
        private static void aci$exactRawBurst(@Coerce Object row,Vec3 at,double radius,float power,long seed,Operation<Void> stock){
            ScopedChainReaction.explode(row,at,radius,power,()->stock.call(row,at,radius,power,seed));
        }
        @WrapOperation(method="flyBomb",at=@At(value="INVOKE",target=W+"clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"),require=1)
        private static BlockHitResult aci$realBlockClip(ServerLevel w,ClipContext ctx,Operation<BlockHitResult> stock){
            return ScopedChainReaction.clip(w,()->stock.call(w,ctx));
        }
        @WrapOperation(method="flyBomb",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/projectile/ProjectileUtil;getEntityHitResult("+LV+E+V+V+A+F+")Lnet/minecraft/world/phys/EntityHitResult;"),require=1)
        private static EntityHitResult aci$preserveForeignOcclusion(Level w,Entity a,Vec3 from,Vec3 to,AABB box,Predicate<? super Entity> p,Operation<EntityHitResult> stock){
            return ScopedChainReaction.collision(w,a,from,to,box,()->stock.call(w,a,from,to,box,p));
        }
        @WrapOperation(method="nextTarget",at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;"+A+F+")Ljava/util/List;"),require=1)
        private static <T extends LivingEntity> List<T> aci$keepNativeHitAndIncomingCaps(ServerLevel w,Class<T> t,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedChainReaction.nextRoster(w,box,stock.call(w,t,box,p));
        }
        @WrapOperation(method="launchSpark",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$realOriginalSpark(List<?> rows,Object row,Operation<Boolean> stock){
            return ScopedChainReaction.addSpark(rows,row,()->stock.call(rows,row));
        }
        @WrapOperation(method="impact",at=@At(value="INVOKE",target=BLASTS+"terrain("+W+L+V+"DF)I"),require=1)
        private static int aci$noOwnedTerrain(ServerLevel w,LivingEntity a,Vec3 center,double r,float damage,Operation<Integer> stock,@Coerce Object row,Vec3 actual){
            return ScopedChainReaction.terrain(row)?stock.call(w,a,center,r,damage):0;
        }
        @WrapOperation(method="explode",at=@At(value="INVOKE",target=BLASTS+"blast("+W+L+V+"DF"+D+"D"+F+")Ljava/util/List;"),require=1)
        private static List<LivingEntity> aci$nativeBlast(ServerLevel w,LivingEntity a,Vec3 center,double radius,float power,DamageSource raw,double force,Predicate<LivingEntity> p,Operation<List<LivingEntity>> stock){
            return ScopedChainReaction.blast(w,a,center,radius,power,raw,force,()->stock.call(w,a,center,radius,power,raw,force,p));
        }
    }
    @Pseudo @Mixin(targets=ScopedChainReaction.TYPE+"$Cast",remap=false)
    abstract static class Cast implements ScopedChainReaction.Row {
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("caster") public abstract LivingEntity aci$actor();
        @Accessor("source") public abstract DamageSource aci$source();
        @Accessor("mastered") public abstract boolean aci$mastered();
        @Accessor("hits") public abstract Map<UUID,Integer> aci$hits();
        @Accessor("burst") public abstract Set<UUID> aci$burst();
        @Accessor("sparks") public abstract List<?> aci$sparks();
        @Accessor("bombPos") public abstract Vec3 aci$pos();
        @Accessor("bombVel") public abstract Vec3 aci$vel();
        @Accessor("bombAge") public abstract int aci$age();
        @Accessor("bombLife") public abstract int aci$life();
        @Accessor("bombLive") public abstract boolean aci$live();
        @Accessor("sparkCount") public abstract int aci$count();
    }
    @Pseudo @Mixin(targets=ScopedChainReaction.TYPE+"$Spark",remap=false)
    abstract static class Spark implements ScopedChainReaction.Spark {
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("from") public abstract Vec3 aci$from();
        @Accessor("aim") public abstract Vec3 aci$aim();
        @Accessor("age") public abstract int aci$age();
        @Accessor("hopsLeft") public abstract int aci$hops();
    }
    @Pseudo @Mixin(value=ExplosionBlasts.class,remap=false)
    abstract static class Blasts {
        @WrapOperation(method="blast",at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;"+A+F+")Ljava/util/List;"),require=1)
        private static <T extends LivingEntity> List<T> aci$originalRoster(ServerLevel w,Class<T> kind,AABB box,Predicate<? super T> p,Operation<List<T>> stock,ServerLevel world,LivingEntity actor,Vec3 center,double radius,float amount,DamageSource raw,double force,Predicate<LivingEntity> nativePredicate){
            return ScopedChainReaction.blastRoster(w,box,raw,stock.call(w,kind,box,p));
        }
        @WrapOperation(method="hurt",at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD),require=1)
        private static void aci$originalNativeIframeReset(LivingEntity t,int n,Operation<Void> stock,LivingEntity target,DamageSource raw,float amount){
            if(ScopedChainReaction.reset(t,n,raw))stock.call(t,n);
        }
        @WrapOperation(method="hurt",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private static boolean aci$ownedExactFirstAndSparkHits(LivingEntity t,DamageSource raw,float power,Operation<Boolean> stock){
            return ScopedChainReaction.hurt(t,raw,power,()->stock.call(t,raw,power));
        }
        @WrapOperation(method="blast",at=@At(value="INVOKE",target=BLASTS+"push("+L+V+"D)V"),require=1)
        private static void aci$exactNativePush(LivingEntity t,Vec3 position,double scale,Operation<Void> stock,ServerLevel world,LivingEntity actor,Vec3 center,double radius,float amount,DamageSource raw,double force,Predicate<LivingEntity> nativePredicate){
            ScopedChainReaction.nativePush(t,position,scale,raw,()->stock.call(t,position,scale));
        }
        @WrapOperation(method="push",at=@At(value="INVOKE",target=L+"push(DDD)V"),require=1)
        private static void aci$boundedNativeMotion(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            if(ScopedChainReaction.push(t,x,y,z))stock.call(t,x,y,z);
        }
        @WrapOperation(method="push",at=@At(value="FIELD",target=L+"hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
        private static void aci$boundedNativeImpulseMarker(LivingEntity t,boolean mark,Operation<Void> stock){
            if(ScopedChainReaction.mark(t,mark))stock.call(t,mark);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Inputs {
        @WrapOperation(method={"startHoldSkill("+I+"II)Z","handleSkillRelease"},at=@At(value="INVOKE",target=I+"canActivateSkill("+L+"I)Z"),require=2)
        private boolean aci$neverEvaluateReplacement(ManasSkillInstance i,LivingEntity a,int m,Operation<Boolean> stock){
            return ScopedChainReaction.canActivate(i,a,m,()->stock.call(i,a,m));
        }
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+MANAS+"II)V"),require=1)
        private void aci$genuineNewExactHeldRow(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            ScopedChainReaction.registerInput(a,skill,m,k,()->stock.call(a,skill,m,k));
        }
    }
}
