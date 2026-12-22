package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.BeamArt;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ConeArt;
import net.minecraft.world.phys.AABB;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedArcaneBeams;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class ScopedArcaneBeamFormsMixin {
    @Unique private static final String P="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/";
    @Unique private static final String F=P+"SlayerForms;";
    @Unique private static final String K=P+"SlayerArts$Striker;";
    @Unique private static final String W="Lnet/minecraft/server/level/ServerLevel;";
    @Unique private static final String E="Lnet/minecraft/world/entity/LivingEntity;";
    @Unique private static final String V="Lnet/minecraft/world/phys/Vec3;";
    @WrapOperation(method={"beam","cone"},require=2,at=@At(value="INVOKE",target="Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z"))
    private static boolean aci$preservePrior(List<Object> q,Predicate<Object> pred,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return ScopedArcaneBeams.preserve(q,k,()->stock.call(q,pred));
    }
    @WrapOperation(method="beam",require=1,at=@At(value="INVOKE",target=F+"arcane("+K+"D)"+K))
    private static SlayerArts.Striker aci$ordinaryRequiem(SlayerArts.Striker k,double multiplier,Operation<SlayerArts.Striker> stock){
        return ScopedArcaneBeams.ordinary(k,()->stock.call(k,multiplier));
    }
    @WrapOperation(method="beam",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownedBeam(List<Object> q,Object record,Operation<Boolean> stock,
            @Local(argsOnly=true) ServerLevel w,@Local(argsOnly=true) SlayerArts.Striker k,@Local(argsOnly=true) BeamArt art){
        return ScopedArcaneBeams.append(q,record,w,k,art,()->stock.call(q,record));
    }
    @WrapOperation(method="cone",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownedCone(List<Object> q,Object record,Operation<Boolean> stock,
            @Local(argsOnly=true) ServerLevel w,@Local(argsOnly=true) SlayerArts.Striker k,@Local(argsOnly=true) ConeArt art){
        return ScopedArcaneBeams.append(q,record,w,k,art,()->stock.call(q,record));
    }
    @WrapOperation(method="tickCones",require=1,at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends LivingEntity> List<T> aci$originalCone(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> each,Operation<List<T>> stock){
        return ScopedArcaneBeams.coneTargets(w,type,box,each,p->stock.call(w,type,box,p));
    }
    @WrapOperation(method="tickCones",require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push("+E+V+"D)V"))
    private static void aci$noForeignConeMotion(LivingEntity t,Vec3 dir,double n,Operation<Void> stock){
        if(ScopedArcaneBeams.coneMotion(t))stock.call(t,dir,n);
    }

    @WrapMethod(method={"tickBeams","tickCones"})
    private static void aci$nativeTick(MinecraftServer s,Operation<Void> stock){ScopedArcaneBeams.tick(s,()->stock.call(s));}
    @WrapOperation(method={"tickBeams","tickCones"},require=2,at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object aci$beamKey(Iterator<?> iter,Operation<Object> stock){return ScopedArcaneBeams.record(stock.call(iter));}
    @WrapOperation(method={"tickBeams","tickCones"},require=2,at=@At(value="INVOKE",target=F+"gone("+E+W+")Z"))
    private static boolean aci$detachGone(LivingEntity a,ServerLevel w,Operation<Boolean> stock){return ScopedArcaneBeams.gone(a,w,()->stock.call(a,w));}
    @WrapOperation(method="tickBeams",require=1,at=@At(value="INVOKE",target=F+"beamEnd("+W+E+"D)"+V))
    private static Vec3 aci$boundedRay(ServerLevel w,LivingEntity a,double length,Operation<Vec3> stock){
        return ScopedArcaneBeams.beamEnd(w,a,length,()->stock.call(w,a,length));
    }
    @WrapOperation(method="tickBeams",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along("+W+E+V+V+"D)Ljava/util/List;"))
    private static List<LivingEntity> aci$existingOriginal(ServerLevel w,LivingEntity a,Vec3 from,Vec3 end,double r,Operation<List<LivingEntity>> stock){
        return ScopedArcaneBeams.targets(w,a,from,end,r,()->stock.call(w,a,from,end,r));
    }
    @WrapOperation(method={"tickBeams","tickCones"},require=2,at=@At(value="INVOKE",target=F+"strike("+K+E+"FF)V"))
    private static void aci$naturalStrike(SlayerArts.Striker k,LivingEntity t,float raw,float seconds,Operation<Void> stock){
        ScopedArcaneBeams.strike(k,t,raw,seconds,()->stock.call(k,t,raw,seconds));
    }
    @WrapOperation(method="tickBeams",require=1,at=@At(value="INVOKE",
         target="Lcom/github/hvnbael/trnightmare/event/TimestopHandler;addEntityFreeze("+E+E+"IFZ)V"))
    private static void aci$noUnownedFreeze(LivingEntity t,LivingEntity a,int ticks,float bonus,boolean defer,Operation<Void> stock){
        if(ScopedArcaneBeams.freeze(a))stock.call(t,a,ticks,bonus,defer);
    }
    @WrapOperation(method="touch",require=1,at=@At(value="INVOKE",target=F+"effect("+E+"Lnet/minecraft/core/Holder;FI)V"))
    private static void aci$nativeFear(LivingEntity t,Holder<MobEffect> effect,float seconds,int amp,Operation<Void> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        ScopedArcaneBeams.effect(k,t,effect,seconds,amp,()->stock.call(t,effect,seconds,amp));
    }
}
