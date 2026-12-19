package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedTimeReactions;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo @Mixin(targets=ScopedTimeReactions.TIME,remap=false)
abstract class ScopedTimeEchoReactionMixin {
    @WrapOperation(method="startEcho",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$armEcho(Map<Object,Object> map,Object k,Object v,Operation<Object> op,ServerLevel w,LivingEntity a,long seed){
        return ScopedTimeReactions.arm(map,k,v,w,a,false,()->op.call(map,k,v));
    }
    @WrapOperation(method="onHit",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$recordNativeEcho(List<Object> list,Object v,Operation<Boolean> op,LivingEntity t,DamageSource d,float n){
        return ScopedTimeReactions.echoQueue(v,t,d,n,()->op.call(list,v));
    }
    @WrapOperation(method="tickEchoes",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,ordinal=1,target="Lcom/github/hvnbael/trnightmare/ability/magic/time/TimeMagic$PendingEcho;target:Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$currentEcho(@Coerce Object v,Operation<LivingEntity> op,@Share("aci$pendingEcho") LocalRef<Object> data){
        data.set(v);return op.call(v);
    }
    @WrapOperation(method="tickEchoes",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$stillOriginalPair(LivingEntity t,DamageSource d,float n,Operation<Boolean> op,@Share("aci$pendingEcho") LocalRef<Object> data){
        return ScopedTimeReactions.echoHit(data.get(),t,d,n,()->op.call(t,d,n));
    }
}
