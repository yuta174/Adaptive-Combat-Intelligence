package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={"com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$FrostNova"},remap=false)
abstract class GrimoireBurstFrostMixin {
    @WrapOperation(method="cast", at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private List<LivingEntity> aci$burstTargets(ServerLevel w,LivingEntity caster,Vec3 center,double radius,boolean switchValue,Operation<List<LivingEntity>> stock){
        return GrimoireBursts.targets(w,caster,center,radius,()->stock.call(w,caster,center,radius,switchValue));
    }
    @WrapOperation(method="cast", at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void aci$burstStrike(LivingEntity t,DamageSource cause,float damage,Operation<Void> stock){
        GrimoireBursts.strike(t,()->stock.call(t,cause,damage));
    }
    @WrapOperation(method="cast", at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$burstStatus(LivingEntity target,MobEffectInstance effect,Entity source,Operation<Boolean> stock){
        return GrimoireBursts.effect(target)&&stock.call(target,effect,source);
    }
}
