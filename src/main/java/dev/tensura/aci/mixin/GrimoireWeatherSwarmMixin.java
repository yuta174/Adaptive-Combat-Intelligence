package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$SwarmOfFlies",remap=false)
abstract class GrimoireWeatherSwarmMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;schedule(ILjava/lang/Runnable;)V"))
    private void aci$fourNativePulses(int delay,Runnable work,Operation<Void> original){
        GrimoireBursts.schedule(delay,work,(ticks,callback)->original.call(ticks,callback));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private static List<LivingEntity> aci$nativeConeOnly(ServerLevel w,LivingEntity a,Vec3 center,double radius,boolean los,Operation<List<LivingEntity>> original){
        return GrimoireBursts.targets(w,a,center,radius,()->original.call(w,a,center,radius,los));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$originalSwarmDamage(LivingEntity t,DamageSource d,float amount,Operation<Void> original){
        GrimoireBursts.swarmHit(t,d,amount,()->original.call(t,d,amount));
    }
}
