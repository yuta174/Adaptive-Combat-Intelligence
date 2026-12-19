package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLumin;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=ScopedLumin.LUMIN,remap=false)
public abstract class ScopedLuminStepMixin {
    private static final String OWN="Lcom/github/hvnbael/trnightmare/ability/magic/light/LuminMagic;";
    @WrapMethod(method="step")
    private static boolean aci$transaction(ServerLevel w,LivingEntity a,DamageSource d,float amount,long seed,Operation<Boolean> stock){
        return ScopedLumin.step(w,a,d,amount,()->stock.call(w,a,d,amount,seed));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target=OWN+"stepTarget(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$verifiedEndpoint(ServerLevel w,LivingEntity a,Operation<Vec3> stock){
        return ScopedLumin.stepTarget(w,a,()->stock.call(w,a));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target=OWN+"along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;DLnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;"))
    private static List<LivingEntity> aci$nativePath(ServerLevel w,LivingEntity a,Vec3 start,Vec3 end,double width,LivingEntity except,
                             Operation<List<LivingEntity>> stock){
        return ScopedLumin.stepTargets(a,stock.call(w,a,start,end,width,except));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$nativeHit(LivingEntity t,DamageSource d,float amount,boolean mode,Operation<Boolean> stock){
        return ScopedLumin.stepDamage(t,d,amount,()->stock.call(t,d,amount,mode));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private static void aci$move(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedLumin.stepMove(a,new Vec3(x,y,z),()->stock.call(a,x,y,z));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$nativeFallProtection(Map<Object,Object> map,Object key,Object until,Operation<Object> stock){
        return ScopedLumin.stepNoFall(map,key,until,()->stock.call(map,key,until));
    }
}
