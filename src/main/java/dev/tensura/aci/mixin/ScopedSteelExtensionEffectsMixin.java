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
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo @Mixin(targets=ScopedChantedSteel.STEEL,remap=false)
public abstract class ScopedSteelExtensionEffectsMixin {
    private static final String ROOT="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic";
    @WrapOperation(method="startField",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownField(List<Object> queue,Object entry,Operation<Boolean> op,ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,int life){
        return ScopedChantedSteel.extend(entry,w,a,d,p,life,()->op.call(queue,entry));
    }
    @WrapOperation(method="startRain",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownRain(List<Object> queue,Object entry,Operation<Boolean> op,ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,long seed){
        return ScopedChantedSteel.extend(entry,w,a,d,p,0,()->op.call(queue,entry));
    }
    @WrapOperation(method="startSwing",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownSwing(List<Object> queue,Object entry,Operation<Boolean> op,ServerLevel w,LivingEntity a,DamageSource d){
        return ScopedChantedSteel.extend(entry,w,a,d,null,0,()->op.call(queue,entry));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",ordinal=0,target=ROOT+"$Field;level()Lnet/minecraft/server/level/ServerLevel;"))
    private static ServerLevel aci$field(@Coerce Object record,Operation<ServerLevel> op,@Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        state.set(ScopedChantedSteel.extension(record));return op.call(record);
    }
    @WrapOperation(method="tickSwings",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,ordinal=0,target=ROOT+"$Swing;level:Lnet/minecraft/server/level/ServerLevel;"))
    private static ServerLevel aci$swing(@Coerce Object record,Operation<ServerLevel> op,@Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        state.set(ScopedChantedSteel.extension(record));return op.call(record);
    }
    @WrapOperation(method="land",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,ordinal=0,target=ROOT+"$Rain;level:Lnet/minecraft/server/level/ServerLevel;"))
    private static ServerLevel aci$rain(@Coerce Object record,Operation<ServerLevel> op,@Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        state.set(ScopedChantedSteel.extension(record));return op.call(record);
    }
    @WrapOperation(method={"tickFields","tickSwings","land"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$originalMob(ServerLevel w,Class<T> runtime,AABB area,Predicate<? super T> filter,Operation<List<T>> op,
                  @Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        var x=state.get();if(!ScopedChantedSteel.extPulse(x))return List.of();
        return ScopedChantedSteel.filter(x,op.call(w,runtime,area,filter));
    }
    @WrapOperation(method={"tickFields","tickSwings","land"},at=@At(value="INVOKE",target=ROOT+";hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$originalDamage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> op,
                  @Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        return ScopedChantedSteel.extHit(state.get(),t,d,amount,()->op.call(t,d,amount));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$originalSlow(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> op,@Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        return ScopedChantedSteel.extSlow(state.get(),t,e,a,()->op.call(t,e,a));
    }
    @WrapOperation(method="tickSwings",at=@At(value="INVOKE",target=ROOT+";pushAlong(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$originalSwing(LivingEntity t,Vec3 direction,double strength,Operation<Void> op,@Share("aci$extended") LocalRef<ScopedChantedSteel.Lease> state){
        if(ScopedChantedSteel.extPush(state.get(),t,direction,strength))op.call(t,direction,strength);
    }
}
