package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLavaMagicConfig;
import org.objectweb.asm.Opcodes;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedLavaAssault;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedLavaAssault.L+"LavaMagic",remap=false)
abstract class ScopedLavaAssaultController {
    @Unique private static final String L="Lcom/github/hvnbael/trnightmare/ability/magic/fire/lava/LavaMagic";
    @Unique private static final String HIT=L+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z";
    @Unique private static final String BURN=L+";ignite(Lnet/minecraft/world/entity/LivingEntity;F)V";
    @Unique private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @WrapOperation(method="fireFist",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$newFist(List<Object> list,Object b,Operation<Boolean> original,ServerLevel w,LavaMagic.Striker s,long seed){
        return ScopedLavaAssault.insert(ScopedLavaAssault.FIST,b,w,s,()->original.call(list,b));
    }
    @WrapOperation(method="startVolcano",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$newVolcano(List<Object> list,Object b,Operation<Boolean> original,ServerLevel w,LavaMagic.Striker s,Vec3 point,long seed){
        return ScopedLavaAssault.insert(ScopedLavaAssault.VOLCANO,b,w,s,()->original.call(list,b));
    }
    @WrapOperation(method="startEruption",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$newEruption(List<Object> list,Object b,Operation<Boolean> original,ServerLevel w,LavaMagic.Striker s,Vec3 point,long seed){
        return ScopedLavaAssault.insert(ScopedLavaAssault.ERUPTION,b,w,s,()->original.call(list,b));
    }
    @Inject(method="tickEruptions",at=@At("HEAD"))
    private static void aci$pruneEruptions(MinecraftServer s,CallbackInfo ci){ScopedLavaAssault.prune(s,ScopedLavaAssault.ERUPTION);}
    @WrapMethod(method="erupt")
    private static void aci$oneExactEruption(@Coerce Object originalBody,NightmareLavaMagicConfig.GreatEruption cfg,Operation<Void> stock){
        ScopedLavaAssault.erupt(originalBody,()->stock.call(originalBody,cfg));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target=L+";enemiesIn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DDD)Ljava/util/List;"))
    private static List<LivingEntity> aci$trulyInNativeEruption(ServerLevel w,LivingEntity owner,Vec3 p,double r,double b,double h,Operation<List<LivingEntity>> stock){
        return ScopedLavaAssault.targets(ScopedLavaAssault.eruptionFrame(),()->stock.call(w,owner,p,r,b,h));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target=HIT))
    private static boolean aci$originalEruptionHit(LavaMagic.Striker s,LivingEntity t,float damage,Operation<Boolean> stock){
        return ScopedLavaAssault.strike(ScopedLavaAssault.eruptionFrame(),s,t,damage,()->stock.call(s,t,damage));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target=BURN))
    private static void aci$originalEruptionFire(LivingEntity t,float seconds,Operation<Void> stock){
        ScopedLavaAssault.ignite(ScopedLavaAssault.eruptionFrame(),t,seconds,()->stock.call(t,seconds));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$boundedNativeLift(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        if(ScopedLavaAssault.lift(ScopedLavaAssault.eruptionFrame(),t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$nativeLiftFlag(LivingEntity t,boolean flag,Operation<Void> stock){
        if(ScopedLavaAssault.lifted(ScopedLavaAssault.eruptionFrame(),t,flag))stock.call(t,flag);
    }
    @Inject(method="tickFists",at=@At("HEAD"))
    private static void aci$pruneFists(MinecraftServer s,CallbackInfo ci){ScopedLavaAssault.prune(s,ScopedLavaAssault.FIST);}
    @Inject(method="tickVolcanoes",at=@At("HEAD"))
    private static void aci$pruneVolcanoes(MinecraftServer s,CallbackInfo ci){ScopedLavaAssault.prune(s,ScopedLavaAssault.VOLCANO);}
    @WrapOperation(method="tickVolcanoes",require=1,at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
    private static Object aci$captureRecord(Iterator<?> i,Operation<Object> stock,@Share("aci$volcano")LocalRef<ScopedLavaAssault.Frame> f){
        var raw=stock.call(i);f.set(ScopedLavaAssault.frame(raw));return raw;
    }
    @WrapMethod(method="fistImpact")
    private static void aci$exactImpact(@Coerce Object record,Vec3 point,LivingEntity victim,Operation<Void> nativeImpact){
        ScopedLavaAssault.impact(record,victim,()->nativeImpact.call(record,point,victim));
    }
    @WrapOperation(method="fistImpact",require=1,at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$nativeFistSplash(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> filter,
                                                               Operation<List<T>> stock){
        return ScopedLavaAssault.targets(ScopedLavaAssault.impactFrame(),()->stock.call(w,type,box,filter));
    }
    @WrapOperation(method="fistImpact",require=2,at=@At(value="INVOKE",target=HIT))
    private static boolean aci$fistStrike(LavaMagic.Striker source,LivingEntity t,float amount,Operation<Boolean> hit){
        return ScopedLavaAssault.strike(ScopedLavaAssault.impactFrame(),source,t,amount,()->hit.call(source,t,amount));
    }
    @WrapOperation(method="fistImpact",require=2,at=@At(value="INVOKE",target=BURN))
    private static void aci$fistFire(LivingEntity t,float seconds,Operation<Void> fire){
        ScopedLavaAssault.ignite(ScopedLavaAssault.impactFrame(),t,seconds,()->fire.call(t,seconds));
    }
    @WrapOperation(method="fistImpact",require=1,at=@At(value="INVOKE",target=L+";shove(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"))
    private static void aci$fistPush(LivingEntity t,Vec3 dir,double s,double y,Operation<Void> push){
        if(ScopedLavaAssault.push(ScopedLavaAssault.impactFrame(),t,dir,s,y))push.call(t,dir,s,y);
    }
    @WrapOperation(method="pickImpact",require=1,at=@At(value="INVOKE",target=L+";enemiesIn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DDD)Ljava/util/List;"))
    private static List<LivingEntity> aci$originalNativeSeek(ServerLevel w,LivingEntity caster,Vec3 p,double r,double b,double h,
                                          Operation<List<LivingEntity>> stock,@Coerce Object record,double nativeRadius){
        return ScopedLavaAssault.targets(ScopedLavaAssault.frame(record),()->stock.call(w,caster,p,r,b,h));
    }
    @WrapOperation(method="tickVolcanoes",require=1,at=@At(value="INVOKE",target=L+";pickImpact("+L+"$Volcano;D)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$pinnedNativeImpactPoint(@Coerce Object record,double radius,Operation<Vec3> stock){
        return ScopedLavaAssault.impactPoint(record,stock.call(record,radius));
    }
    @WrapOperation(method="tickVolcanoes",require=1,at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$nativeVolcanoTargets(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> filter,
                                Operation<List<T>> stock,@Share("aci$volcano")LocalRef<ScopedLavaAssault.Frame> f){
        return ScopedLavaAssault.targets(f.get(),()->stock.call(w,type,box,filter));
    }
    @WrapOperation(method="tickVolcanoes",require=1,at=@At(value="INVOKE",target=HIT))
    private static boolean aci$actualLavaHit(LavaMagic.Striker source,LivingEntity t,float amount,Operation<Boolean> hit,
                                          @Share("aci$volcano")LocalRef<ScopedLavaAssault.Frame> f){
        return ScopedLavaAssault.strike(f.get(),source,t,amount,()->hit.call(source,t,amount));
    }
    @WrapOperation(method="tickVolcanoes",require=1,at=@At(value="INVOKE",target=BURN))
    private static void aci$volcanoFire(LivingEntity t,float seconds,Operation<Void> fire,
                                      @Share("aci$volcano")LocalRef<ScopedLavaAssault.Frame> f){
        ScopedLavaAssault.ignite(f.get(),t,seconds,()->fire.call(t,seconds));
    }
}
