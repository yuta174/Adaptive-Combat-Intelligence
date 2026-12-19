package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedTimeReactions;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedTimeReactions.JULIUS,remap=false)
abstract class ScopedTimeGlimpseReactionMixin {
    @WrapOperation(method="startGlimpse",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$armGlimpse(Map<Object,Object> map,Object k,Object v,Operation<Object> op,ServerLevel w,LivingEntity a,long seed){
        return ScopedTimeReactions.arm(map,k,v,w,a,true,()->op.call(map,k,v));
    }
    @WrapMethod(method="tryGlimpseDodge")
    private static boolean aci$head(LivingEntity actor,DamageSource source,float amount,Operation<Boolean> op){
        return ScopedTimeReactions.dodge(actor,source,amount,()->op.call(actor,source,amount));
    }
    @WrapOperation(method="timeSkip",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private static boolean aci$safeLoadedLanding(ServerLevel w,Entity a,AABB shape,Operation<Boolean> op){
        return ScopedTimeReactions.landing(w,a,shape,()->op.call(w,a,shape));
    }
}
