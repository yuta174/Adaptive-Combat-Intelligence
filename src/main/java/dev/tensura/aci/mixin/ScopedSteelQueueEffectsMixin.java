package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedChantedSteel;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo
@Mixin(targets=ScopedChantedSteel.STEEL,remap=false)
public abstract class ScopedSteelQueueEffectsMixin {
    private static final String ROOT="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic";
    @WrapOperation(method="startRoar",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$recordRoar(List<Object> queue,Object entry,Operation<Boolean> call,
             ServerLevel l,LivingEntity caster,DamageSource d,float amount){
        return ScopedChantedSteel.arm(entry,l,caster,d,null,0,amount,false,()->call.call(queue,entry));
    }
    @WrapOperation(method="launchSpike",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$recordSpike(List<Object> queue,Object entry,Operation<Boolean> call,
             ServerLevel l,LivingEntity caster,DamageSource d,LivingEntity victim,int travel,float amount,Vec3 end){
        return ScopedChantedSteel.arm(entry,l,caster,d,victim,travel,amount,true,()->call.call(queue,entry));
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=ROOT+"$Roar;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$roar(@Coerce Object record,Operation<ServerLevel> call,@Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        current.set(((ScopedChantedSteel.Carrier)record).aci$steelLease());
        return call.call(record);
    }
    @WrapOperation(method="tickSpikes",at=@At(value="INVOKE",target=ROOT+"$Spike;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$spike(@Coerce Object record,Operation<ServerLevel> call,@Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        current.set(((ScopedChantedSteel.Carrier)record).aci$steelLease());
        return call.call(record);
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$select(ServerLevel l,Class<T> type,AABB b,Predicate<? super T> predicate,
             Operation<List<T>> call,@Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        return ScopedChantedSteel.filter(current.get(),call.call(l,type,b,predicate));
    }
    @WrapOperation(method="tickSpikes",at=@At(value="INVOKE",target=ROOT+"$Spike;target()Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$target(@Coerce Object entry,Operation<LivingEntity> call,
                                         @Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        var t=call.call(entry);return current.get()==null||current.get().allows(t)?t:null;
    }
    @WrapOperation(method={"tickRoars","tickSpikes"},at=@At(value="INVOKE",target=ROOT+";hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$hurt(LivingEntity t,DamageSource d,float amount,Operation<Boolean> call,
                                    @Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        return ScopedChantedSteel.damage(current.get(),t,d,amount,()->call.call(t,d,amount));
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=ROOT+";shredArmor(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$shred(LivingEntity t,int amount,Operation<Void> call,@Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        if(current.get()==null||current.get().allows(t)&&amount==12)call.call(t,amount);
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=ROOT+";pushAlong(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity t,Vec3 v,double amount,Operation<Void> call,@Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        if(current.get()==null||current.get().allows(t)&&amount==.35)call.call(t,v,amount);
    }
    @WrapOperation(method="tickSpikes",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$bleed(LivingEntity t,MobEffectInstance status,Entity a,Operation<Boolean> call,
             @Share("aci$lease") LocalRef<ScopedChantedSteel.Lease> current){
        return (current.get()==null||current.get().allows(t)&&status.getDuration()==60&&status.getAmplifier()==0)&&call.call(t,status,a);
    }
}
