package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedMerlinPress;
import dev.tensura.aci.ScopedShadowDragonCrash;
import dev.tensura.aci.ScopedShadowSacredGrief;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
public abstract class ScopedShadowChantsSplitMixin {
    @WrapOperation(method="hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;FF)Z",
        require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$directFire(Entity target,DamageSource d,float amount,Operation<Boolean> stock){
        return GrimoireBursts.fireDirect(target,d,()->dev.tensura.aci.ScopedCompanionDragonForce.direct(target,d,amount,()->stock.call(target,d,amount)));
    }
    @WrapOperation(method="hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;FF)Z",
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$separateCuts(Entity target,DamageSource second,float b,DamageSource first,float a,Operation<Boolean> stock){
        return ScopedMerlinPress.split(target,first,second,()->GrimoireBursts.gravitySplit(target,first,second,()->GrimoireBursts.firePair(target,second,first,()->ScopedShadowDragonCrash.damagePair(target,second,b,first,a,()->ScopedShadowSacredGrief.pair(target,second,b,first,a,()->dev.tensura.aci.ScopedCompanionDragonForce.split(target,second,b,first,a,()->stock.call(target,second,b,first,a)))))));
    }
}
