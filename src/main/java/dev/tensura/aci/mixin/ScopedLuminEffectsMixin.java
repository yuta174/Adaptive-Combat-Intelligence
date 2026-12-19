package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedLumin;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedLumin.LUMIN,remap=false)
public abstract class ScopedLuminEffectsMixin {
    private static final String ROOT="Lcom/github/hvnbael/trnightmare/ability/magic/light/LuminMagic";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    private static final String DROP=ROOT+";drop(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/LivingEntity;)V";
    @WrapOperation(method="flash",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$flashTarget(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> p,
             Operation<List<T>> stock,ServerLevel world,LivingEntity a,long seed){
        return ScopedLumin.flashTargets(a,stock.call(w,type,b,p));
    }
    @WrapOperation(method="flash",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$blind(LivingEntity t,MobEffectInstance status,Entity source,Operation<Boolean> stock){
        return ScopedLumin.flashBlind(t,source,status,()->stock.call(t,status,source));
    }
    @WrapOperation(method="flash",at=@At(value="INVOKE",target=DROP))
    private static void aci$initDrop(Mob t,LivingEntity a,Operation<Void> stock){ScopedLumin.drop(t,a,()->stock.call(t,a));}
    @WrapOperation(method="tickLocks",at=@At(value="INVOKE",target=DROP))
    private static void aci$lockedDrop(Mob t,LivingEntity a,Operation<Void> stock){ScopedLumin.lockedDrop(t,a,()->stock.call(t,a));}
    @WrapOperation(method="flash",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$lock(Map<Object,Object> map,Object key,Object value,Operation<Object> stock,ServerLevel world,LivingEntity a,long seed){
        return ScopedLumin.lock(a,map,key,value,()->stock.call(map,key,value));
    }
    @WrapOperation(method="startRain",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$rainStart(List<Object> list,Object object,Operation<Boolean> stock,
             ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,float damage,long seed){
        return ScopedLumin.rainStart(object,w,a,d,center,damage,()->stock.call(list,object));
    }
    @WrapOperation(method="tickRains",at=@At(value="FIELD",target=ROOT+"$Rain;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$rainContext(@Coerce Object object,Operation<ServerLevel> stock,
                                    @Share("aci$rain") LocalRef<ScopedLumin.Lease> current){
        current.set(((ScopedLumin.RainCarrier)object).aci$luminLease());
        return stock.call(object);
    }
    @WrapOperation(method="tickRains",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$rainTarget(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> p,
                        Operation<List<T>> stock,@Share("aci$rain") LocalRef<ScopedLumin.Lease> current){
        return ScopedLumin.rainTargets(current.get(),stock.call(w,type,b,p));
    }
    @WrapOperation(method="tickRains",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$damage(LivingEntity t,DamageSource d,float amount,boolean penetrate,Operation<Boolean> stock,
                            @Share("aci$rain") LocalRef<ScopedLumin.Lease> current){
        return ScopedLumin.rainDamage(current.get(),t,d,amount,()->stock.call(t,d,amount,penetrate));
    }
}
