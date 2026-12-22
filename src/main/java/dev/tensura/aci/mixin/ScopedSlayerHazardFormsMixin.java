package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedSlayerHazards;
import dev.tensura.aci.ScopedMushroomFallout;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class ScopedSlayerHazardFormsMixin{
    @Unique private static final String P="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/";
    @Unique private static final String A="Lnet/minecraft/server/level/ServerLevel;";
    @Unique private static final String E="Lnet/minecraft/world/entity/LivingEntity;";
    @Unique private static final String K="Lcom/github/hvnbael/trnightmare/feature/dragonslayer/ArcaneSlayerElement;";
    @Unique private static final String Q="Lnet/minecraft/world/phys/Vec3;";
    @Unique private static final String H="SlayerHazards;lingerAt("+A+E+K+Q+"DI)V";
    @WrapMethod(method="strike")
    private static void aci$originalDirectPulse(SlayerArts.Striker k,LivingEntity t,float raw,float secs,Operation<Void> stock){
        ScopedSlayerHazards.hit(k,t,()->stock.call(k,t,raw,secs));
    }
    @WrapMethod(method="touch")
    private static void aci$sourceScopedAftermath(SlayerArts.Striker k,LivingEntity t,float raw,float secs,Operation<Void> stock){
        ScopedSlayerHazards.touch(k,t,()->stock.call(k,t,raw,secs));
    }
    @WrapOperation(method="zone",at=@At(value="INVOKE",target=P+H),require=1)
    private static void aci$zonePatch(ServerLevel w,LivingEntity a,ArcaneSlayerElement school,Vec3 p,double size,int ticks,Operation<Void> stock,
          @Local(argsOnly=true) SlayerArts.Striker k){
        ScopedSlayerHazards.linger(k,w,a,school,p,size,ticks,()->stock.call(w,a,school,p,size,ticks));
    }
    @ModifyExpressionValue(method="tickBursts",at=@At(value="INVOKE",ordinal=0,target=P+"SlayerForms$Burst;striker()"+P+"SlayerArts$Striker;"),require=1)
    private static SlayerArts.Striker aci$nativeBurstKey(SlayerArts.Striker k,@Share("aciHazardBurstKey") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @WrapOperation(method="tickBursts",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownedNativeFallout(List<?> q,Object child,Operation<Boolean> stock,
          @Share("aciHazardBurstKey") LocalRef<SlayerArts.Striker> ref){
        return ScopedMushroomFallout.childAdd(q,child,ref.get(),()->stock.call(q,child));
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target=P+H),require=2)
    private static void aci$burstPatch(ServerLevel w,LivingEntity a,ArcaneSlayerElement school,Vec3 p,double size,int ticks,Operation<Void> stock,
          @Share("aciHazardBurstKey") LocalRef<SlayerArts.Striker> ref){
        ScopedSlayerHazards.linger(ref.get(),w,a,school,p,size,ticks,()->stock.call(w,a,school,p,size,ticks));
    }
    @WrapOperation(method="touch",at=@At(value="INVOKE",target=P+H),require=2)
    private static void aci$directPatch(ServerLevel w,LivingEntity a,ArcaneSlayerElement school,Vec3 p,double size,int ticks,Operation<Void> stock){
        ScopedSlayerHazards.touchLinger(w,a,school,p,size,ticks,()->stock.call(w,a,school,p,size,ticks));
    }
    @WrapOperation(method="touch",at=@At(value="INVOKE",target=P+"SlayerHazards;afflict("+E+E+"ZI)V"),require=2)
    private static void aci$directDebuff(LivingEntity t,LivingEntity a,boolean r,int duration,Operation<Void> stock){
        ScopedSlayerHazards.touchAfflict(t,a,r,duration,()->stock.call(t,a,r,duration));
    }
    @WrapOperation(method="touch",at=@At(value="INVOKE",target=P+"SlayerForms;irradiate("+P+"SlayerArts$Striker;"+E+"I)V"),require=1)
    private static void aci$doseContext(SlayerArts.Striker k,LivingEntity t,int add,Operation<Void> stock){
        ScopedSlayerHazards.dose(k,t,add,()->stock.call(k,t,add));
    }
    @ModifyExpressionValue(method={"irradiate","meltdown"},at=@At(value="FIELD",target=P+"SlayerForms;RADIATION:Ljava/util/Map;"),require=2)
    private static Map<UUID,Object> aci$nativeOnePairLedger(Map<UUID,Object> stock){return ScopedSlayerHazards.doseMap(stock);}
    @WrapOperation(method="meltdown",at=@At(value="INVOKE",target=A+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static <T extends LivingEntity> List<T> aci$noNewMeltdownTarget(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> filter,Operation<List<T>> stock){
        return stock.call(w,type,box,(Predicate<T>)e->ScopedSlayerHazards.meltdownTarget(e)&&filter.test(e));
    }
}
