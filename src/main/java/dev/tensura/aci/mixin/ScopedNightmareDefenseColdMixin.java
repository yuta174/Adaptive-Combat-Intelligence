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

import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.SteelMagicHandler",remap=false)
abstract class ScopedNightmareDefenseColdMixin implements NightmareDefenseStances.SteelHook {
    @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;scaled(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private static boolean aci$endColdLeaseBeforeFireHeat(LivingEntity a,Operation<Boolean> original,LivingIncomingDamageEvent event){
        NightmareDefenseStances.nativeColdScales(a,event.getSource());return original.call(a);
    }
}
