package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire",remap=false)
public abstract class GrimoirePressureScopeMixin {
    private static final String N="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire";
    @WrapOperation(method="openZone",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$zone(List<Object> list,Object record,Operation<Boolean> nativeList,@Coerce Object kind,
                                  ServerLevel w,LivingEntity a,Vec3 center,double radius,int ticks,DamageSource source){
        return GrimoireBursts.admitPressure(list,record,kind,w,a,center,radius,ticks,source,()->nativeList.call(list,record));
    }
    @WrapOperation(method="tickZones",at=@At(value="FIELD",target=N+"$Zone;until:J",opcode=Opcodes.GETFIELD,ordinal=0))
    private static long aci$expireRecord(@Coerce Object record,Operation<Long> nativeTime){
        return GrimoireBursts.pressureExpiry(record,nativeTime.call(record));
    }
    @WrapOperation(method={"pulseSilence","tickZero"},at=@At(value="INVOKE",target=N+";livingIn("+N+"$Zone;)Ljava/util/List;"),require=2)
    private static List<LivingEntity> aci$originalOnly(@Coerce Object record,Operation<List<LivingEntity>> nativeScan){
        return GrimoireBursts.pressureTargets(record,()->nativeScan.call(record));
    }
    @WrapOperation(method="tickZero",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$disableProjectileMutation(ServerLevel w,Class<T> type,AABB bound,
                         Predicate<? super T> eligibility,Operation<List<T>> nativeScan,@Coerce Object record){
        return GrimoireBursts.pressureOwned(record)?List.of():nativeScan.call(w,type,bound,eligibility);
    }
    @WrapOperation(method={"pulseSilence","tickZero"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=2)
    private static boolean aci$effect(LivingEntity target,MobEffectInstance effect,Entity source,
                         Operation<Boolean> nativeEffect,@Coerce Object record){
        return GrimoireBursts.pressureEffect(record,target,effect,source,()->nativeEffect.call(target,effect,source));
    }
}
