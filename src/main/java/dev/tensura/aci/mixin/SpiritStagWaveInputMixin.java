package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SpiritStagSolarWave;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.light.SolarWaveMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SolarWaveMagic.class,remap=false)
abstract class SpiritStagWaveInputMixin {
    @WrapMethod(method="onRelease")
    private void aci$scope(ManasSkillInstance i,LivingEntity a,int duration,int slot,int mode,Operation<Void> op){
        if(SpiritStagSolarWave.enter(i,a,duration,mode))op.call(i,a,duration,slot,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$beforeDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> op){
        return !SpiritStagSolarWave.beforeDebit(a,i,m)||op.call(a,i,m);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$oneWave(Level l,Entity p,Operation<Boolean> op){return SpiritStagSolarWave.spawn(l,p,()->op.call(l,p));}
}
