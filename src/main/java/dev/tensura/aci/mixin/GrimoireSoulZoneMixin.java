package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire",remap=false)
abstract class GrimoireSoulZoneMixin {
    @WrapOperation(method="pulseDanse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire;livingIn(Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire$Zone;)Ljava/util/List;"))
    private static List<LivingEntity> aci$hostileOriginalRoster(@Coerce Object zone,Operation<List<LivingEntity>> original){
        return GrimoireBursts.pressureTargets(zone,()->original.call(zone));
    }
    @WrapOperation(method="pulseDanse",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$noNewAllyCarry(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> original,@Coerce Object zone){
        return !GrimoireBursts.pressureOwned(zone)&&original.call(t,e,a);
    }
    @WrapOperation(method="pulseDanse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$originalDarkness(LivingEntity t,DamageSource d,float damage,Operation<Void> original,@Coerce Object zone){
        if(GrimoireBursts.danseDamage(zone,t,d,damage))original.call(t,d,damage);
    }
    @WrapOperation(method="pulseDanse",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;drainEnergy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;DZLio/github/manasmods/tensura/util/EnergyHelper$DrainType;Lio/github/manasmods/tensura/util/EnergyHelper$GainType;)Z"))
    private static boolean aci$originalDrain(LivingEntity t,Entity a,double n,boolean flag,EnergyHelper.DrainType drain,
            EnergyHelper.GainType gain,Operation<Boolean> original,@Coerce Object zone){
        return (!GrimoireBursts.pressureOwned(zone)||n==500D&&!flag&&drain==EnergyHelper.DrainType.MAGICULE&&gain==EnergyHelper.GainType.NONE
            &&GrimoireBursts.danseAllowed(zone,t,a))&&original.call(t,a,n,flag,drain,gain);
    }
    @WrapMethod(method="onDeath")
    private static void aci$rememberNativeDeath(LivingDeathEvent event,Operation<Void> original){
        GrimoireBursts.scopeDeath(event,()->original.call(event));
    }
    @WrapOperation(method="onDeath",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire$Zone;holds(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$onlyOriginalVictim(@Coerce Object zone,Entity victim,Operation<Boolean> original){
        return GrimoireBursts.tollContains(zone,victim,()->original.call(zone,victim));
    }
    @WrapOperation(method="onDeath",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire;addSoul(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerLevel;)V"))
    private static void aci$oneConfirmedSoul(LivingEntity a,LivingEntity victim,ServerLevel world,Operation<Void> original){
        GrimoireBursts.captureSoul(a,victim,world,()->original.call(a,victim,world));
    }
}
