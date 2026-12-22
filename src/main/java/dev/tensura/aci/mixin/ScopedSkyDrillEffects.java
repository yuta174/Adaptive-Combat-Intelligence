package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.*;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedSkyDrill.PKG+"SkyDragonMagic",remap=false)
abstract class ScopedSkyDrillEffects {
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    private static final String DRILL="Lcom/github/hvnbael/trnightmare/ability/magic/wind/skydragon/SkyDragonMagic$Drill;";
    @Inject(method="startDrill",at=@At("HEAD"),require=1)
    private static void aci$validateCast(ServerLevel w,DragonSlayerKit.Striker c,CallbackInfo ci){GrimoireBursts.drillPreflight(w,c);}
    @WrapOperation(method="startDrill",at=@At(value="INVOKE",target=KIT+";lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"),require=1)
    private static LivingEntity aci$nativeAim(LivingEntity a,double ray,Operation<LivingEntity> stock){
        return GrimoireBursts.drillSelected(a,ray,stock.call(a,ray));
    }
    @WrapOperation(method="startDrill",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$captureDrill(List<?> q,Object rec,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker c){
        return GrimoireBursts.admitDrill(q,rec,w,c,()->stock.call(q,rec));
    }
    @Inject(method="tickDrills",at=@At("HEAD"),require=1)
    private static void aci$removeInvalid(MinecraftServer s,CallbackInfo ci){ScopedSkyDrill.prune(s);}
    @WrapOperation(method="tickDrills",at=@At(value="FIELD",target=DRILL+"level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0),require=1)
    private static ServerLevel aci$owner(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$drill") LocalRef<Object> local){
        local.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickDrills",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static <T extends Entity> List<T> aci$scopeScan(ServerLevel w,Class<T> kind,AABB a,Predicate<? super T> p,Operation<List<T>> stock,
            @Share("aci$drill") LocalRef<Object> local){
        return ScopedSkyDrill.targets(local.get(),w,kind,()->stock.call(w,kind,a,p));
    }
    @WrapOperation(method="tickDrills",at=@At(value="INVOKE",target=KIT+"$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"),require=1)
    private static boolean aci$scopePulse(DragonSlayerKit.Striker c,LivingEntity t,float raw,Operation<Boolean> stock,
            @Share("aci$drill") LocalRef<Object> local){
        return ScopedSkyDrill.pulse(local.get(),c,t,raw,()->stock.call(c,t,raw));
    }
    @WrapOperation(method="tickDrills",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),require=1)
    private static void aci$scopeLift(LivingEntity t,Vec3 v,Operation<Void> stock,@Share("aci$drill") LocalRef<Object> local){
        ScopedSkyDrill.move(local.get(),t,v,false,()->stock.call(t,v));
    }
    @WrapOperation(method="tickDrills",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
    private static void aci$scopeLiftFlag(LivingEntity t,boolean flag,Operation<Void> stock,@Share("aci$drill") LocalRef<Object> local){
        if(ScopedSkyDrill.mayMark(local.get(),t,false))stock.call(t,flag);
    }
    @WrapOperation(method="tickDrills",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD),require=1)
    private static void aci$scopeLiftFall(LivingEntity t,float d,Operation<Void> stock,@Share("aci$drill") LocalRef<Object> local){
        if(ScopedSkyDrill.mayMark(local.get(),t,false))stock.call(t,d);
    }
    @WrapOperation(method="tickDrills",at=@At(value="INVOKE",target=KIT+";noFall(Lnet/minecraft/world/entity/LivingEntity;I)V"),require=1)
    private static void aci$scopeLiftGrace(LivingEntity t,int d,Operation<Void> stock,@Share("aci$drill") LocalRef<Object> local){
        ScopedSkyDrill.noFall(local.get(),t,d,false,()->stock.call(t,d));
    }
    @WrapOperation(method="release",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"),require=1)
    private static void aci$scopeRelease(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Coerce Object r){
        ScopedSkyDrill.move(r,t,new Vec3(x,y,z),true,()->stock.call(t,x,y,z));
    }
    @WrapOperation(method="release",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=1)
    private static void aci$scopeReleaseFlag(LivingEntity t,boolean flag,Operation<Void> stock,@Coerce Object r){
        if(ScopedSkyDrill.mayMark(r,t,true))stock.call(t,flag);
    }
    @WrapOperation(method="release",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD),require=1)
    private static void aci$scopeReleaseFall(LivingEntity t,float d,Operation<Void> stock,@Coerce Object r){
        if(ScopedSkyDrill.mayMark(r,t,true))stock.call(t,d);
    }
    @WrapOperation(method="release",at=@At(value="INVOKE",target=KIT+";noFall(Lnet/minecraft/world/entity/LivingEntity;I)V"),require=1)
    private static void aci$scopeReleaseGrace(LivingEntity t,int d,Operation<Void> stock,@Coerce Object r){
        ScopedSkyDrill.noFall(r,t,d,true,()->stock.call(t,d));
    }
    @Inject(method="release",at=@At("RETURN"),require=1)
    private static void aci$terminal(@Coerce Object r,
             com.github.hvnbael.trnightmare.config.ability.magic.NightmareSkyDragonMagicConfig.SkyDrill q,CallbackInfo ci){ScopedSkyDrill.endMotion(r);}
}
