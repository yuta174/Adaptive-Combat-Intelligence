package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers",remap=false)
public abstract class GrimoireSeekerScopeMixin {
    private static final String OWN="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/GrimoireSeekers";
    private static final String NEAR=OWN+";nearest(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/entity/LivingEntity;";
    private static final String LAUNCH=OWN+";launch(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;"
        +OWN+"$Spec;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;I)V";
    @WrapOperation(method="launch",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$seek(List<Object> nativeList,Object record,Operation<Boolean> stock,
             ServerLevel w,LivingEntity a,DamageSource d,GrimoireSeekers.Spec s,Vec3 p,Vec3 v,LivingEntity t,int delay){
        return GrimoireBursts.launchSeeker(w,a,d,s,p,t,delay,record,()->stock.call(nativeList,record));
    }
    @WrapOperation(method="startOrbit",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$orbit(Map<Object,Object> nativeMap,Object key,Object record,Operation<Object> stock,
             ServerLevel w,LivingEntity a,DamageSource d,GrimoireSeekers.Spec spec,double range,int rate,int count,int hover){
        return GrimoireBursts.startOrbit(w,a,d,spec,range,rate,count,hover,nativeMap,key,record,()->stock.call(nativeMap,key,record));
    }
    @WrapOperation(method="tickOrbits",at=@At(value="FIELD",target=OWN+"$Orbit;until:J",opcode=Opcodes.GETFIELD,ordinal=0))
    private static long aci$orbitContext(@Coerce Object record,Operation<Long> stock,@Share("aci$orbit") LocalRef<GrimoireBursts.Frame> f){
        var x=GrimoireBursts.owned(record);f.set(x);
        return GrimoireBursts.orbitUntil(x,stock.call(record));
    }
    @WrapOperation(method="tickOrbits",at=@At(value="INVOKE",target=NEAR))
    private static LivingEntity aci$orbitTarget(ServerLevel w,LivingEntity a,Vec3 pos,double range,Operation<LivingEntity> stock,
                                    @Share("aci$orbit") LocalRef<GrimoireBursts.Frame> f){
        return GrimoireBursts.orbitTarget(f.get(),()->stock.call(w,a,pos,range));
    }
    @WrapOperation(method="tickOrbits",at=@At(value="INVOKE",target=LAUNCH))
    private static void aci$orbShot(ServerLevel w,LivingEntity a,DamageSource d,GrimoireSeekers.Spec s,Vec3 p,Vec3 v,
                        LivingEntity t,int delay,Operation<Void> stock,@Share("aci$orbit") LocalRef<GrimoireBursts.Frame> f){
        GrimoireBursts.orbitLaunch(f.get(),()->stock.call(w,a,d,s,p,v,t,delay));
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target=OWN+";tickSeeker("+OWN+"$Seeker;)Z"))
    private static boolean aci$tickShard(@Coerce Object r,Operation<Boolean> stock){
        return GrimoireBursts.seekerTick(r,((GrimoireSeekerPosition)r).aci$pos(),()->stock.call(r));
    }
    @WrapOperation(method="tickSeeker",at=@At(value="INVOKE",target=NEAR))
    private static LivingEntity aci$neverReacquire(ServerLevel w,LivingEntity a,Vec3 pos,double range,Operation<LivingEntity> stock){
        return GrimoireBursts.seekerRetarget(()->stock.call(w,a,pos,range));
    }
    @WrapOperation(method="tickSeeker",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$hit(LivingEntity t,DamageSource d,float damage,Operation<Void> stock){
        GrimoireBursts.seekerHit(t,d,damage,()->stock.call(t,d,damage));
    }
}
