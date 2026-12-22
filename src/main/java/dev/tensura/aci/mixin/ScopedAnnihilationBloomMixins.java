package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedAnnihilationBloom;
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
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedAnnihilationBloomMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        MANAS="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        W="Lnet/minecraft/server/level/ServerLevel;",V="Lnet/minecraft/world/phys/Vec3;",A="Lnet/minecraft/world/phys/AABB;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",F="Ljava/util/function/Predicate;",
        BLASTS="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;",
        SPELL="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/AnnihilationBloomMagic;",
        ROW="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/AnnihilationBloomMagic$Cloud;";
    @Pseudo @Mixin(targets=ScopedAnnihilationBloom.TYPE,remap=false)
    abstract static class Skill implements ScopedAnnihilationBloom.Woven {
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=1)
        private CompoundTag aci$noPersistPrivateChantTag(ManasSkillInstance i,Operation<CompoundTag> stock,ManasSkillInstance held,LivingEntity a,int age,int mode){
            return ScopedAnnihilationBloom.chantCircle(a,i,mode)?stock.call(i):new CompoundTag();
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;"+L+"Lnet/minecraft/nbt/CompoundTag;F"+V+I+"ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"),require=1)
        private MagicCircle aci$noPrivateChantBody(float size,int time,MagicCircleVariant v,LivingEntity a,CompoundTag tag,float speed,Vec3 offset,ManasSkillInstance i,int m,Pair<Double,Double> cost,Operation<MagicCircle> stock){
            return ScopedAnnihilationBloom.chantCircle(a,i,m)?stock.call(size,time,v,a,tag,speed,offset,i,m,cost):null;
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$singleThresholdPayment(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedAnnihilationBloom.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=SPELL+"form("+W+L+I+"I)V"),require=1)
        private void aci$actualNativeCloud(@Coerce Object spell,ServerLevel w,LivingEntity a,ManasSkillInstance i,int m,Operation<Void> stock){
            ScopedAnnihilationBloom.form(w,a,i,m,()->stock.call(spell,w,a,i,m));
        }
        @WrapOperation(method="form",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;"+L+"DDZZZ)"+E),require=1)
        private Entity aci$preserveNativeSelection(Class<?> type,LivingEntity a,double range,double radius,boolean a1,boolean a2,boolean a3,Operation<Entity> stock){
            return ScopedAnnihilationBloom.selected(a,stock.call(type,a,range,radius,a1,a2,a3));
        }
        @WrapOperation(method="form",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private Object aci$ownExactlyInsertedCloud(Map<?,?> rows,Object key,Object row,Operation<Object> stock){
            return ScopedAnnihilationBloom.insert(rows,key,row,()->stock.call(rows,key,row));
        }
        @WrapMethod(method="onRelease")
        private void aci$nativeCloudNormalRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int m,Operation<Void> stock){
            ScopedAnnihilationBloom.releaseInput(i,a,age,key,m,true,()->stock.call(i,a,age,key,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private Object aci$removeOnlyOwnedCloud(Map<?,?> rows,Object key,Operation<Object> stock){
            return ScopedAnnihilationBloom.remove(rows,key,()->stock.call(rows,key));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=SPELL+"detonate("+ROW+")V"),require=1)
        private void aci$ownProviderDetonation(@Coerce Object row,Operation<Void> stock){
            ScopedAnnihilationBloom.detonate(row,()->stock.call(row));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=SPELL+"detonate("+ROW+")V"),require=1)
        private static void aci$neverExpireOwnedPrivateCloudIntoUnscopedBlast(@Coerce Object row,Operation<Void> stock){
            ScopedAnnihilationBloom.detonate(row,()->stock.call(row));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;"+A+F+")Ljava/util/List;"),require=1)
        private static <T extends LivingEntity> List<T> aci$actualSelfRiskAndOriginal(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock,@Coerce Object row){
            return ScopedAnnihilationBloom.roster(row,w,box,stock.call(w,type,box,p));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=BLASTS+"hurt("+L+D+"F)Z"),require=1)
        private static boolean aci$exactOneNativePiercingHit(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock,@Coerce Object row){
            return ScopedAnnihilationBloom.hurt(row,t,d,amount,()->stock.call(t,d,amount));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=BLASTS+"push("+L+V+"D)V"),require=1)
        private static void aci$realOriginalBlastImpulse(LivingEntity t,Vec3 c,double force,Operation<Void> stock,@Coerce Object row){
            ScopedAnnihilationBloom.nativePush(row,t,c,force,()->stock.call(t,c,force));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=BLASTS+"terrain("+W+L+V+"DF)I"),require=1)
        private static int aci$noOwnedTerrain(ServerLevel w,LivingEntity a,Vec3 c,double r,float amount,Operation<Integer> stock,@Coerce Object row){
            return ScopedAnnihilationBloom.terrain(row)?stock.call(w,a,c,r,amount):0;
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$neverAdmitMasteredBurn(List<?> list,Object burn,Operation<Boolean> stock,@Coerce Object row){
            return ScopedAnnihilationBloom.burn(row)&&stock.call(list,burn);
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private static void aci$native90SecondCooldown(ManasSkillInstance i,int s,int m,Operation<Void> stock,@Coerce Object row){
            ScopedAnnihilationBloom.cooldown(row,i,s,m,()->stock.call(i,s,m));
        }
    }
    @Pseudo @Mixin(targets=ScopedAnnihilationBloom.TYPE+"$Cloud",remap=false)
    abstract static class Cloud implements ScopedAnnihilationBloom.Row {
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("caster") public abstract LivingEntity aci$actor();
        @Accessor("instance") public abstract ManasSkillInstance aci$skill();
        @Accessor("mode") public abstract int aci$mode();
        @Accessor("mastered") public abstract boolean aci$mastered();
        @Accessor("locked") public abstract LivingEntity aci$locked();
        @Accessor("center") public abstract Vec3 aci$center();
        @Accessor("formed") public abstract long aci$formed();
        @Accessor("seed") public abstract long aci$seed();
    }
    @Pseudo @Mixin(value=ExplosionBlasts.class,remap=false)
    abstract static class Push {
        @WrapOperation(method="push",at=@At(value="INVOKE",target=L+"push(DDD)V"),require=1)
        private static void aci$preserveNativeWardenZeroImpulse(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            if(ScopedAnnihilationBloom.push(t,x,y,z))stock.call(t,x,y,z);
        }
        @WrapOperation(method="push",at=@At(value="FIELD",target=L+"hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
        private static void aci$ownedImpulseMarker(LivingEntity t,boolean mark,Operation<Void> stock){
            if(ScopedAnnihilationBloom.mark(t,mark))stock.call(t,mark);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Inputs {
        @WrapOperation(method={"startHoldSkill("+I+"II)Z","handleSkillRelease"},at=@At(value="INVOKE",target=I+"canActivateSkill("+L+"I)Z"),require=2)
        private boolean aci$neverEvaluateReplacement(ManasSkillInstance i,LivingEntity a,int m,Operation<Boolean> stock){
            return ScopedAnnihilationBloom.canActivate(i,a,m,()->stock.call(i,a,m));
        }
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+MANAS+"II)V"),require=1)
        private void aci$genuineNewExactHeldRow(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            ScopedAnnihilationBloom.registerInput(a,skill,m,k,()->stock.call(a,skill,m,k));
        }
    }
}
