package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$ShatterNote",remap=false)
abstract class GrimoireSonicShatterMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void aci$exactSoundStrike(LivingEntity t,DamageSource d,float amount,Operation<Void> original){
        GrimoireBursts.shatterStrike(t,d,amount,()->original.call(t,d,amount));
    }
    @WrapOperation(method="breakBarriers",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyOriginallyHeldBarriers(ServerLevel w,Class<T> type,AABB area,Predicate<? super T> nativeFilter,
            Operation<List<T>> original,ServerLevel level,LivingEntity caster,LivingEntity target,Vec3 center,double radius){
        return original.call(w,type,area,(Predicate<T>)(x->GrimoireBursts.shatterBarrier(target,x)&&nativeFilter.test(x)));
    }
    @WrapOperation(method="breakBarriers",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/barrier/BarrierEntity;discard()V"))
    private static void aci$recheckBody(BarrierEntity body,Operation<Void> original,ServerLevel w,LivingEntity caster,LivingEntity t,Vec3 pos,double r){
        if(GrimoireBursts.shatterBarrier(t,body))original.call(body);
    }
    @WrapOperation(method="breakBarriers",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private static boolean aci$onlyOriginalSelfShield(LivingEntity t,Holder<MobEffect> e,Operation<Boolean> original){
        return GrimoireBursts.shatterNativeStatus(t,e)&&original.call(t,e);
    }
}
