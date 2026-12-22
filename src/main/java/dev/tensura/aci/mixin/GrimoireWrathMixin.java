package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$WrathOfTheGods",remap=false)
abstract class GrimoireWrathMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private List<LivingEntity> aci$originalResponse(ServerLevel w,LivingEntity a,Vec3 p,double radius,boolean ray,Operation<List<LivingEntity>> original){
        return GrimoireBursts.targets(w,a,p,radius,()->original.call(w,a,p,radius,ray));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void aci$nativeStrike(LivingEntity t,DamageSource d,float amount,Operation<Void> original){
        GrimoireBursts.wrathStrike(t,d,amount,()->original.call(t,d,amount));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void aci$nativePush(LivingEntity t,double x,double y,double z,Operation<Void> original){
        if(GrimoireBursts.wrathPush(t,x,y,z))original.call(t,x,y,z);
    }
    @WrapOperation(method="cast",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
    private void aci$nativeMovementSync(LivingEntity t,boolean x,Operation<Void> original){
        if(GrimoireBursts.wrathNetwork(t))original.call(t,x);
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$neverClearForeignProjectiles(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> filter,Operation<List<T>> original){
        return GrimoireBursts.wrathScoped()?List.of():original.call(w,type,box,filter);
    }
}
