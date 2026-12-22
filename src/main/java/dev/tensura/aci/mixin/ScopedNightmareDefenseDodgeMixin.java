package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmareDefenseStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.PoisonMagicHandler",remap=false)
abstract class ScopedNightmareDefenseDodgeMixin implements NightmareDefenseStances.DetectHook {
    @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;heard(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$sourceBoundDodge(LivingEntity a,Entity t,Operation<Boolean> original,LivingIncomingDamageEvent event){
        return NightmareDefenseStances.heard(a,t,event.getSource())&&original.call(a,t);
    }
    @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;listening(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private static boolean aci$stillOwnedDodge(LivingEntity a,Operation<Boolean> original,LivingIncomingDamageEvent event){
        return NightmareDefenseStances.heard(a,event.getSource().getEntity(),event.getSource())&&original.call(a);
    }
}
