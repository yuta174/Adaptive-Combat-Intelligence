package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.beam.GravityCollapseEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNuclearCollapse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.function.BiConsumer;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedNuclearCollapseMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        W="Lnet/minecraft/server/level/ServerLevel;",V="Lnet/minecraft/world/phys/Vec3;",D="Lnet/minecraft/world/damagesource/DamageSource;",
        B="Lcom/github/hvnbael/trnightmare/entity/beam/GravityCollapseEntity;",
        SCAN="Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;",
        Q="Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;";
    @Pseudo @Mixin(targets=ScopedNuclearCollapse.TYPE,remap=false)
    abstract static class Spell implements ScopedNuclearCollapse.Woven{
        @WrapOperation(method={"getMagiculeCost","onHeld","onRelease"},at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=3)
        private CompoundTag aci$ownedNativeCharge(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNuclearCollapse.nativeTag(i,()->stock.call(i));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$oneActualChargeDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedNuclearCollapse.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=B+"launch("+V+"DDFFIIDDZ"+I+"Ljava/util/function/Supplier;)V"),require=1)
        private void aci$exactOnceLaunch(GravityCollapseEntity b,Vec3 dir,double speed,double range,float damage,float radius,int field,int pull,
                double force,double pullForce,boolean allies,ManasSkillInstance i,Supplier<DamageSource> src,Operation<Void> stock){
            ScopedNuclearCollapse.launch(b,dir,speed,range,damage,radius,field,pull,force,pullForce,allies,i,src,
                ()->stock.call(b,dir,speed,range,damage,radius,field,pull,force,pullForce,allies,i,src));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private void aci$stockCooldown(ManasSkillInstance i,int sec,int m,Operation<Void> stock){
            ScopedNuclearCollapse.cooldown(i,sec,m,()->stock.call(i,sec,m));
        }
    }
    @Pseudo @Mixin(targets=ScopedNuclearCollapse.BODY,remap=false)
    abstract static class Body implements ScopedNuclearCollapse.BodyState{
        @Accessor("owner") public abstract LivingEntity aci$owner();
        @Accessor("instance") public abstract ManasSkillInstance aci$skill();
        @Accessor("damageSource") public abstract Supplier<DamageSource> aci$source();
        @Accessor("hitter") public abstract BiConsumer<LivingEntity,Float> aci$hitter();
        @Accessor("debris") public abstract List<?> aci$debris();
        @Accessor("damage") public abstract float aci$damage();
        @Unique private GravityCollapseEntity aci$body(){return (GravityCollapseEntity)(Object)this;}
        @WrapOperation(method="form",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity("+E+")Z"),require=1)
        private static boolean aci$markActualFormedCore(Level w,Entity b,Operation<Boolean> stock){
            return ScopedNuclearCollapse.inserted(w,b,()->stock.call(w,b));
        }
        @WrapMethod(method="tick")
        private void aci$nativePhases(Operation<Void> stock){ScopedNuclearCollapse.nativeTick(aci$body(),()->stock.call());}
        @WrapMethod(method="remove")
        private void aci$releaseScope(Entity.RemovalReason reason,Operation<Void> stock){
            try{stock.call(reason);}finally{ScopedNuclearCollapse.removed(aci$body());}
        }
        @WrapOperation(method="fly",at=@At(value="INVOKE",target=W+"getEntitiesOfClass("+SCAN+")Ljava/util/List;"),require=1)
        private <T extends LivingEntity> List<T> aci$nativeFlight(ServerLevel w,Class<T> c,AABB a,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedNuclearCollapse.roster(aci$body(),w,a,true,stock.call(w,c,a,p));
        }
        @WrapOperation(method="caught",at=@At(value="INVOKE",target=W+"getEntitiesOfClass("+SCAN+")Ljava/util/List;"),require=1)
        private <T extends LivingEntity> List<T> aci$nativeFieldAndNova(ServerLevel w,Class<T> c,AABB a,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedNuclearCollapse.roster(aci$body(),w,a,false,stock.call(w,c,a,p));
        }
        @WrapOperation(method="pull",at=@At(value="INVOKE",target=W+"getEntities("+E+Q+")Ljava/util/List;"),require=1)
        private List<Entity> aci$nativePullOnlyOriginal(ServerLevel w,Entity center,AABB a,Predicate<? super Entity> p,Operation<List<Entity>> stock){
            return ScopedNuclearCollapse.roster(aci$body(),w,a,false,stock.call(w,center,a,p));
        }
        @WrapOperation(method="crush",at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"),require=1)
        private void aci$crushMotion(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            if(ScopedNuclearCollapse.vector(aci$body(),t,false,new Vec3(x,y,z)))stock.call(t,x,y,z);
        }
        @WrapOperation(method="crush",at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=1)
        private boolean aci$crushSlowness(LivingEntity t,MobEffectInstance s,Operation<Boolean> stock){
            return ScopedNuclearCollapse.slow(aci$body(),t,s,()->stock.call(t,s));
        }
        @WrapOperation(method="pull",at=@At(value="INVOKE",target=E+"setDeltaMovement("+V+")V"),require=2)
        private void aci$pullMotion(Entity t,Vec3 v,Operation<Void> stock){
            if(ScopedNuclearCollapse.vector(aci$body(),t,true,v))stock.call(t,v);
        }
        @WrapOperation(method="pull",at=@At(value="INVOKE",target=E+"discard()V"),require=1)
        private void aci$noForeignNativeRemoval(Entity t,Operation<Void> stock){
            if(ScopedNuclearCollapse.terrain(aci$body()))stock.call(t);
        }
        @WrapOperation(method="crush",at=@At(value="FIELD",target=L+"fallDistance:F",opcode=Opcodes.PUTFIELD),require=1)
        private void aci$crushFall(LivingEntity t,float v,Operation<Void> stock){
            if(ScopedNuclearCollapse.move(aci$body(),t,false))stock.call(t,v);
        }
        @WrapOperation(method="pull",at=@At(value="FIELD",target=L+"fallDistance:F",opcode=Opcodes.PUTFIELD),require=1)
        private void aci$pullFall(LivingEntity t,float v,Operation<Void> stock){
            if(ScopedNuclearCollapse.move(aci$body(),t,true))stock.call(t,v);
        }
        @WrapOperation(method="crush",at=@At(value="INVOKE",target=B+"sync("+L+")V"),require=1)
        private void aci$crushFlags(LivingEntity t,Operation<Void> stock){
            if(ScopedNuclearCollapse.move(aci$body(),t,false))stock.call(t);
        }
        @WrapOperation(method="pull",at=@At(value="FIELD",target=E+"hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
        private void aci$pullMarked(Entity t,boolean v,Operation<Void> stock){
            if(ScopedNuclearCollapse.move(aci$body(),t,true))stock.call(t,v);
        }
        @WrapOperation(method="pull",at=@At(value="FIELD",target=E+"hasImpulse:Z",opcode=Opcodes.PUTFIELD),require=1)
        private void aci$pullImpulse(Entity t,boolean v,Operation<Void> stock){
            if(ScopedNuclearCollapse.move(aci$body(),t,true))stock.call(t,v);
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=B+"ripDebris("+W+")V"),require=2)
        private void aci$noGriefDebris(GravityCollapseEntity b,ServerLevel w,Operation<Void> stock){
            if(ScopedNuclearCollapse.terrain(b))stock.call(b,w);
        }
        @WrapOperation(method="supernova",at=@At(value="INVOKE",target=B+"crater("+W+")V"),require=1)
        private void aci$noGriefCrater(GravityCollapseEntity b,ServerLevel w,Operation<Void> stock){
            if(ScopedNuclearCollapse.terrain(b))stock.call(b,w);
        }
        @WrapOperation(method="supernova",at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD),require=1)
        private void aci$originalRawReset(LivingEntity t,int n,Operation<Void> stock){
            if(ScopedNuclearCollapse.terminalReset(aci$body(),t,n))stock.call(t,n);
        }
        @WrapOperation(method="supernova",at=@At(value="INVOKE",target="Ljava/util/function/Supplier;get()Ljava/lang/Object;"),require=1)
        private Object aci$actualTerminalSource(Supplier<?> maker,Operation<Object> stock){
            return ScopedNuclearCollapse.terminalSource(aci$body(),maker,stock.call(maker));
        }
        @WrapOperation(method="supernova",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private boolean aci$originalActualNova(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedNuclearCollapse.terminalHurt(aci$body(),t,d,n,()->stock.call(t,d,n));
        }
    }
}

