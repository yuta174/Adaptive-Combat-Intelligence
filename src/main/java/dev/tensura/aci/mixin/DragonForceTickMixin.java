package dev.tensura.aci.mixin;
import dev.tensura.aci.DragonForceModes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets={
    "com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonForceMagic",
    "com.github.hvnbael.trnightmare.ability.magic.earth.steel.IronDragonForceMagic",
    "com.github.hvnbael.trnightmare.ability.magic.lightning.lightningdragon.LightningDragonForceMagic",
    "com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.SkyDragonForceMagic",
    "com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonDragonForceMagic"
},remap=false)
abstract class DragonForceTickMixin {
    @Inject(method="tickEveryTick",at=@At("HEAD"),cancellable=true)
    private void aci$checkNativeFastUpkeep(ManasSkillInstance i,LivingEntity caster,CallbackInfo ci){
        if(DragonForceModes.beforeNative(caster,i,true))ci.cancel();
    }
    @Inject(method="onTick",at=@At("HEAD"),cancellable=true)
    private void aci$checkUnexpectedNativeSlowUpkeep(ManasSkillInstance i,LivingEntity caster,CallbackInfo ci){
        if(DragonForceModes.beforeNative(caster,i,false))ci.cancel();
    }
}
