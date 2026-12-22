package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.OrbitArt;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedGravityGodOrbit;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedGravityGodOrbit.PKG+"SlayerForms",remap=false)
abstract class ScopedGravityGodOrbitControllerMixin {
    private static final String FORMS="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;";
    @WrapOperation(method="orbit",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$committedController(Map<?,?> map,Object key,Object record,Operation<Object> stock,
        ServerLevel w,SlayerArts.Striker striker,OrbitArt art){
        return ScopedGravityGodOrbit.bind(map,key,record,w,striker,art,()->stock.call(map,key,record));
    }
    @ModifyExpressionValue(method="tickOrbits",at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
    private static Object aci$currentOrbit(Object record,@Share("aciNativeOrbit") LocalRef<Object> local){
        local.set(record);return record;
    }
    @WrapOperation(method="tickOrbits",at=@At(value="INVOKE",target=FORMS+"gone(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerLevel;)Z"),require=1)
    private static boolean aci$scopeExpiry(LivingEntity a,ServerLevel w,Operation<Boolean> stock,@Share("aciNativeOrbit") LocalRef<Object> local){
        return ScopedGravityGodOrbit.gone(local.get(),stock.call(a,w));
    }
    @WrapOperation(method="tickOrbits",at=@At(value="INVOKE",target="Ljava/util/Iterator;remove()V"),require=1)
    private static void aci$identityRetire(Iterator<?> iterator,Operation<Void> stock,@Share("aciNativeOrbit") LocalRef<Object> local){
        ScopedGravityGodOrbit.retire(local.get(),()->stock.call(iterator));
    }
    @WrapOperation(method="tickOrbits",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$originalRoster(ServerLevel w,Class<LivingEntity> cls,AABB box,
        Predicate<? super LivingEntity> predicate,Operation<List<LivingEntity>> stock,@Share("aciNativeOrbit") LocalRef<Object> local){
        return ScopedGravityGodOrbit.orbitRoster(local.get(),w,box,()->stock.call(w,cls,box,predicate));
    }
    @WrapOperation(method="tickOrbits",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$associateNativeChild(List<?> shots,Object shot,Operation<Boolean> stock,@Share("aciNativeOrbit") LocalRef<Object> local){
        return ScopedGravityGodOrbit.child(local.get(),shots,shot,()->stock.call(shots,shot));
    }
}
