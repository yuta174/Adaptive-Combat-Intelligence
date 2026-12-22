package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeDominance;
import dev.tensura.aci.ScopedMarionette;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.DominateMagic;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=DominateMagic.class,remap=false)
abstract class ScopedNativeDominanceCommitMixin {
    @WrapOperation(method="dominate",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private static boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedMarionette.controlDebit(a,i,mode,()->ScopedNativeDominance.debit(a,i,mode,()->original.call(a,i,mode)));
    }
    @WrapOperation(method="dominate",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"),require=2)
    private static boolean aci$effect(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill i,int mode,Operation<Boolean> original){
        return ScopedMarionette.mindWrite(t,e,a,i,mode,()->ScopedNativeDominance.install(t,e,a,i,mode,()->original.call(t,e,a,i,mode)));
    }
    @WrapOperation(method="dominate",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setTemporaryOwner(Ljava/util/UUID;)V"))
    private static void aci$custody(IExistence data,UUID owner,Operation<Void> original,
         ManasSkillInstance i,LivingEntity a,int mode,LivingEntity t,double ep,int duration){
        ScopedMarionette.ownerWrite(data,owner,i,a,mode,t,ep,duration,
            ()->ScopedNativeDominance.custody(data,owner,()->original.call(data,owner),a,t,i,mode,duration));
    }
    @WrapOperation(method="dominate",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/SubordinateHelper;removeTarget(Lnet/minecraft/world/entity/Mob;)V"))
    private static void aci$marionetteNativeClear(Mob t,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,int mode,LivingEntity target,double ep,int duration){
        ScopedMarionette.clearFoe(a,t,()->stock.call(t));
    }
}
