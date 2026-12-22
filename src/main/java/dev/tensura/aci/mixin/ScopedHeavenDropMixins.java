package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGravityMagicConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedHeavenDrop;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import java.util.function.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedHeavenDropMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        V="Lnet/minecraft/world/phys/Vec3;",D="Lnet/minecraft/world/damagesource/DamageSource;",
        E="Lnet/minecraft/world/entity/Entity;",W="Lnet/minecraft/server/level/ServerLevel;",
        G="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic;",
        CHANT="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/ChantedGravityMagic;",
        SPLIT="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",
        HIT="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt("+L+D+"FZ)Z",
        SD="hurt("+L+D+"FFZ)Z",DB="hurtDouble("+E+D+"F"+D+"F)Z",
        SCAN=W+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
        ADD="Ljava/util/List;add(Ljava/lang/Object;)Z",NEXT="Ljava/util/Iterator;next()Ljava/lang/Object;",
        LAND="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic;slamImpact(Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic$Drop;Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic$Lifted;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareGravityMagicConfig$HeavenDrop;)V";
    @Pseudo @Mixin(targets=ScopedHeavenDrop.TYPE,remap=false)
    abstract static class Skill implements ScopedHeavenDrop.Woven {
        @WrapOperation(method="cast",at=@At(value="INVOKE",target=I+"setCoolDown(II)V"),require=1)
        private void aci$cool(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock){
            ScopedHeavenDrop.cooldown(i,seconds,mode,()->stock.call(i,seconds,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedHeavenDrop.GRAVITY+"ChantedGravityMagic",remap=false)
    abstract static class Input {
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedHeavenDrop.pay(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=CHANT+"chantCircle("+I+L+"IF)V"),require=1)
        private void aci$circle(@Coerce Object spell,ManasSkillInstance i,LivingEntity a,int m,float radius,Operation<Void> stock){
            if(ScopedHeavenDrop.circle(a,i,m))stock.call(spell,i,a,m,radius);
        }
    }
    @Pseudo @Mixin(targets=ScopedHeavenDrop.NATIVE+"$Drop",remap=false)
    abstract static class Drop implements ScopedHeavenDrop.Drop {
        @Accessor("level") public abstract ServerLevel aci$world();
        @Accessor("caster") public abstract LivingEntity aci$caster();
        @Accessor("source") public abstract DamageSource aci$source();
        @Accessor("center") public abstract Vec3 aci$center();
        @Accessor("start") public abstract long aci$start();
        @Accessor("scale") public abstract float aci$scale();
        @Accessor("lifted") public abstract List<?> aci$lifted();
    }
    @Pseudo @Mixin(targets=ScopedHeavenDrop.NATIVE+"$Lifted",remap=false)
    abstract static class Lifted implements ScopedHeavenDrop.Lifted {
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("startY") public abstract double aci$startY();
        @Accessor("peakY") public abstract double aci$peakY();
        @Accessor("highest") public abstract double aci$highest();
        @Accessor("landed") public abstract boolean aci$landed();
    }
    @Pseudo @Mixin(targets=ScopedHeavenDrop.NATIVE,remap=false)
    abstract static class Native {
        @WrapMethod(method="startDrop")
        private static void aci$begin(ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,float scale,long seed,Operation<Void> stock){
            ScopedHeavenDrop.start(w,a,d,p,scale,()->stock.call(w,a,d,p,scale,seed));
        }
        @WrapOperation(method="startDrop",at=@At(value="INVOKE",target=SCAN),require=1)
        private static <T extends LivingEntity> List<T> aci$original(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedHeavenDrop.select(w,type,box,p,q->stock.call(w,type,box,q));
        }
        @WrapOperation(method="startDrop",at=@At(value="INVOKE",target=ADD,ordinal=0),require=1)
        private static boolean aci$lift(List<?> list,Object row,Operation<Boolean> stock){
            return ScopedHeavenDrop.addLift(list,row,()->stock.call(list,row));
        }
        @WrapOperation(method="startDrop",at=@At(value="INVOKE",target=ADD,ordinal=1),require=1)
        private static boolean aci$drop(List<?> list,Object row,Operation<Boolean> stock){
            return ScopedHeavenDrop.addDrop(list,row,()->stock.call(list,row));
        }
        @WrapOperation(method="startDrop",at=@At(value="INVOKE",target=HIT),require=1)
        private static boolean aci$noImmovable(LivingEntity t,DamageSource d,float n,boolean reset,Operation<Boolean> stock){
            return ScopedHeavenDrop.immovableDamage(()->stock.call(t,d,n,reset));
        }
        @WrapMethod(method="tickDrops")
        private static void aci$tick(MinecraftServer server,Operation<Void> stock){
            ScopedHeavenDrop.tick(server,()->stock.call(server));
        }
        @WrapOperation(method="tickDrops",at=@At(value="INVOKE",target=NEXT,ordinal=0),require=1)
        private static Object aci$dropRow(Iterator<?> r,Operation<Object> stock){return ScopedHeavenDrop.nextDrop(stock.call(r));}
        @WrapOperation(method="tickDrops",at=@At(value="INVOKE",target=NEXT,ordinal=1),require=1)
        private static Object aci$liftRow(Iterator<?> r,Operation<Object> stock){return ScopedHeavenDrop.nextLift(stock.call(r));}
        @WrapOperation(method={"startDrop","tickDrops","slamImpact"},at=@At(value="INVOKE",target=G+"guardFall("+L+"I)V"),require=3)
        private static void aci$fallLease(LivingEntity t,int n,Operation<Void> stock){
            ScopedHeavenDrop.guard(t,n,()->stock.call(t,n));
        }
        @WrapOperation(method="guardFall",at=@At(value="INVOKE",target="Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"),require=1)
        private static Object aci$fallMap(Map<?,?> map,Object key,Object v,BiFunction<?,?,?> combine,Operation<Object> stock){
            return ScopedHeavenDrop.guardWrite(map,key,v,combine,m->stock.call(m,key,v,combine));
        }
        @WrapOperation(method="tickDrops",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"),require=1)
        private static void aci$tickFall(LivingEntity t,float d,Operation<Void> stock){
            if(ScopedHeavenDrop.fallDistance(t,d,false))stock.call(t,d);
        }
        @WrapOperation(method="slamImpact",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"),require=1)
        private static void aci$landFall(LivingEntity t,float d,Operation<Void> stock){
            if(ScopedHeavenDrop.fallDistance(t,d,true))stock.call(t,d);
        }
        @WrapOperation(method="tickDrops",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"),require=1)
        private static void aci$nav(PathNavigation p,Operation<Void> stock){if(ScopedHeavenDrop.canStopNavigation(p))stock.call(p);}
        @WrapOperation(method="tickDrops",at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"),require=3)
        private static void aci$kinetics(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedHeavenDrop.move(t,x,y,z,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="tickDrops",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hurtMarked:Z"),require=3)
        private static void aci$sync(LivingEntity t,boolean b,Operation<Void> stock){if(ScopedHeavenDrop.mark(t,b))stock.call(t,b);}
        @WrapOperation(method="tickDrops",at=@At(value="INVOKE",target=LAND),require=1)
        private static void aci$landing(@Coerce Object row,@Coerce Object lifted,NightmareGravityMagicConfig.HeavenDrop cfg,Operation<Void> stock){
            ScopedHeavenDrop.land(row,lifted,()->stock.call(row,lifted,cfg));
        }
        @WrapOperation(method="slamImpact",at=@At(value="INVOKE",target=HIT,ordinal=0),require=1)
        private static boolean aci$direct(LivingEntity t,DamageSource d,float n,boolean reset,Operation<Boolean> stock){
            return ScopedHeavenDrop.direct(t,d,n,reset,()->stock.call(t,d,n,reset));
        }
        @WrapOperation(method="slamImpact",at=@At(value="INVOKE",target=SCAN),require=1)
        private static <T extends LivingEntity> List<T> aci$noBystander(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedHeavenDrop.noSplash(()->stock.call(w,type,box,p));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.GravityMagicHandler",remap=false)
    abstract static class Fall {
        @WrapOperation(method="onIncomingDamage",at=@At(value="INVOKE",target=G+"fallGuarded("+L+")Z"),require=1)
        private static boolean aci$whoFell(LivingEntity t,Operation<Boolean> stock,LivingIncomingDamageEvent e){
            return ScopedHeavenDrop.naturalFall(t,e,()->stock.call(t));
        }
    }
    @Pseudo @Mixin(targets=SPLIT,remap=false)
    abstract static class Split {
        @WrapMethod(method=SD)
        private static boolean aci$main(LivingEntity t,DamageSource d,float total,float part,boolean reset,Operation<Boolean> stock){
            return ScopedHeavenDrop.splitSource(t,d,total,part,reset)&&stock.call(t,d,total,part,reset);
        }
        @WrapOperation(method=SD,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=1)
        private static void aci$firstReset(LivingEntity t,int n,Operation<Void> stock,
            LivingEntity original,DamageSource d,float total,float part,boolean reset){
            if(ScopedHeavenDrop.firstReset(t,n,d))stock.call(t,n);
        }
        @WrapOperation(method=SD,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=3)
        private static boolean aci$declineFallback(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedHeavenDrop.directFallback(()->stock.call(t,d,n));
        }
        @WrapOperation(method=SD,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;"+DB),require=1)
        private static boolean aci$sameVictim(Entity t,DamageSource first,float x,DamageSource next,float y,Operation<Boolean> stock){
            return ScopedHeavenDrop.split(t,first,x,next,y,()->stock.call(t,first,x,next,y));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
    abstract static class Double {
        @WrapOperation(method=DB,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"invulnerableTime:I"),require=2)
        private static void aci$splitFrames(Entity t,int n,Operation<Void> stock,Entity original,DamageSource a,float x,DamageSource b,float y){
            if(ScopedHeavenDrop.halvesReset(t,n,a,b))stock.call(t,n);
        }
        @WrapOperation(method=DB,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"),require=3)
        private static boolean aci$actualHalf(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedHeavenDrop.half(t,d,n,()->stock.call(t,d,n));
        }
    }
    private ScopedHeavenDropMixins(){}
}
