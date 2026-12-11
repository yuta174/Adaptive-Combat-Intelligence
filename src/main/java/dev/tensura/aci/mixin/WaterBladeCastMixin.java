package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.tensura.aci.ProjectileSpells;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="io.github.manasmods.tensura.ability.skill.common.WaterBladeSkill",remap=false)
public abstract class WaterBladeCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity caster,int key,int mode,CallbackInfo ci) {
        if (!ProjectileSpells.claimBladePress(caster,skill,key,mode)) ci.cancel();
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original){
        return ProjectileSpells.bladeOutOfEnergy(actor,skill,mode,()->original.call(actor,skill,mode));
    }

    @Inject(method="shootBlade",at=@At(value="NEW",target="io/github/manasmods/tensura/entity/projectile/magic/WaterBladeProjectile"),cancellable=true)
    private void aci$afterMastery(ManasSkillInstance skill,LivingEntity caster,int mode,CallbackInfo ci) {
        if (!ProjectileSpells.bladePressAuthority(caster,skill,mode)) ci.cancel();
    }

    @WrapOperation(method="shootBlade",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$admit(Level level, Entity shot, Operation<Boolean> original,
                              ManasSkillInstance skill, LivingEntity caster, int mode,
                              @Share("aciRejected") LocalBooleanRef rejected) {
        if (!ProjectileSpells.admitBlade(shot,caster,skill,mode)) {
            rejected.set(true);
            return false;
        }
        boolean inserted=original.call(level,shot);
        ProjectileSpells.bladePlacement(caster,shot,inserted);
        if (!inserted && ProjectileSpells.isCommonBlade(shot)) rejected.set(true);
        return inserted;
    }

    @Inject(method="shootBlade",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),cancellable=true)
    private void aci$muteRejected(ManasSkillInstance skill,LivingEntity caster,int mode,CallbackInfo ci,
                                  @Share("aciRejected") LocalBooleanRef rejected) {
        if (rejected.get()) ci.cancel();
    }
}
