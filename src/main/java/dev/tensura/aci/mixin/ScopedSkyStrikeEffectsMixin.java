package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedSkySupport;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedSkySupport.PKG+"SkyDragonMagic",remap=false)
public abstract class ScopedSkyStrikeEffectsMixin {
    private static final String S="Lcom/github/hvnbael/trnightmare/ability/magic/wind/skydragon/SkyDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=S+";blowProjectiles("+S+"$Breath;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$neverReassignForeignProjectiles(@Coerce Object rec,LivingEntity a,Vec3 at,Vec3 dir,Operation<Void> stock){
        if(GrimoireBursts.skyBlowsForeignProjectiles(rec))stock.call(rec,a,at,dir);
    }
    @Inject(method="startRoar",at=@At("HEAD"))
    private static void aci$preRoar(ServerLevel w,DragonSlayerKit.Striker c,CallbackInfo ci){GrimoireBursts.skyPreflight(w,c,true);}
    @WrapOperation(method="startRoar",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$commitRoar(List<?> q,Object key,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker c){
        return GrimoireBursts.admitSkyStrike(q,key,w,c,true,()->stock.call(q,key));
    }
    @Inject(method="tickBreaths",at=@At("HEAD"))
    private static void aci$pruneRoar(MinecraftServer server,CallbackInfo ci){GrimoireBursts.sweepSkyStrikes(server,true);}
    @WrapOperation(method="tickBreaths",at=@At(value="FIELD",target=S+"$Breath;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$exactRoar(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$sky") LocalRef<Object> local){
        local.set(rec);return stock.call(rec);
    }
    @Inject(method="startWing",at=@At("HEAD"))
    private static void aci$preWing(ServerLevel w,DragonSlayerKit.Striker c,CallbackInfo ci){GrimoireBursts.skyPreflight(w,c,false);}
    @WrapOperation(method="startWing",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$commitWing(List<?> q,Object key,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker c){
        return GrimoireBursts.admitSkyStrike(q,key,w,c,false,()->stock.call(q,key));
    }
    @Inject(method="tickSweeps",at=@At("HEAD"))
    private static void aci$pruneWing(MinecraftServer server,CallbackInfo ci){GrimoireBursts.sweepSkyStrikes(server,false);}
    @WrapOperation(method="tickSweeps",at=@At(value="FIELD",target=S+"$Sweep;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$exactWing(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$sky") LocalRef<Object> local){
        local.set(rec);return stock.call(rec);
    }
    @WrapOperation(method={"tickBreaths","tickSweeps"},at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$foe(ServerLevel w,Class<T> type,AABB area,Predicate<? super T> check,
                             Operation<List<T>> stock,@Share("aci$sky") LocalRef<Object> local){
        return GrimoireBursts.skyStrikeTargets(local.get(),w,type,()->stock.call(w,type,area,check));
    }
    @WrapOperation(method={"tickBreaths","tickSweeps"},at=@At(value="INVOKE",target=KIT+"$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$hit(DragonSlayerKit.Striker c,LivingEntity t,float d,Operation<Boolean> stock,@Share("aci$sky") LocalRef<Object> local){
        return GrimoireBursts.skyStrikeHit(local.get(),c,t,d,()->stock.call(c,t,d));
    }
    @WrapOperation(method={"tickBreaths","tickSweeps"},at=@At(value="INVOKE",target=KIT+";push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$movement(LivingEntity t,Vec3 delta,double d,Operation<Void> stock,@Share("aci$sky") LocalRef<Object> local){
        if(GrimoireBursts.skyStrikeFollow(local.get(),t))stock.call(t,delta,d);
    }
}
