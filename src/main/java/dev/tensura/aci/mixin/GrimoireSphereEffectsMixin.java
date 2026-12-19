package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpheres",remap=false)
abstract class GrimoireSphereEffectsMixin {
    @Unique private static final String RECORD="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/GrimoireSpheres$Sphere;";
    @WrapOperation(method="open",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$own(Map<UUID,Object> map,Object key,Object record,Operation<Object> original){
        return GrimoireBursts.sphereRecord(map,key,record,()->original.call(map,key,record));
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target=RECORD+"until()J"))
    private static long aci$guardLife(@Coerce Object record,Operation<Long> original){
        return GrimoireBursts.sphereExpiry(record,original.call(record));
    }
    @WrapOperation(method="eject",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$ejectOnly(ServerLevel w,Class<T> type,AABB bounds,
                        Predicate<? super T> filter,Operation<List<T>> original,@Coerce Object record){
        return GrimoireBursts.sphereEntities(record,filter,p->original.call(w,type,bounds,p));
    }
    @WrapOperation(method="eject",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$pushOnly(LivingEntity t,double x,double y,double z,Operation<Void> original,@Coerce Object record){
        if(GrimoireBursts.sphereEject(record,t))original.call(t,x,y,z);
    }
    @WrapOperation(method="eject",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$notifyOnly(LivingEntity t,boolean movementChanged,Operation<Void> original,@Coerce Object record){
        if(GrimoireBursts.sphereEject(record,t))original.call(t,movementChanged);
    }
    @WrapOperation(method="stopProjectiles",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$conserveProjectiles(ServerLevel w,Class<T> type,AABB bounds,
                         Predicate<? super T> filter,Operation<List<T>> original,@Coerce Object record){
        return GrimoireBursts.sphereOwned(record)?List.of():original.call(w,type,bounds,filter);
    }
    @WrapOperation(method="onIncomingDamage",require=2,at=@At(value="INVOKE",target=RECORD+"contains(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$blockOnly(@Coerce Object record,Entity entity,Operation<Boolean> original,LivingIncomingDamageEvent event){
        return GrimoireBursts.sphereDamage(record,event)&&original.call(record,entity);
    }
}
