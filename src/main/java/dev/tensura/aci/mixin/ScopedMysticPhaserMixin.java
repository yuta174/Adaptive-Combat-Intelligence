package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ArcaneSenseToggles.MYSTIC_PHASER,remap=false)
abstract class ScopedMysticPhaserMixin implements ArcaneSenseToggles.PhaserWoven {
    @WrapOperation(method={"onToggleOn","onToggleOff"},require=2,
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/extra/ThoughtAccelerationSkill;onToggle(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/resources/ResourceLocation;Z)V"))
    private void aci$nativeThought(ManasSkillInstance i,LivingEntity a,ResourceLocation k,boolean on,Operation<Void> stock){
        ArcaneSenseToggles.phaserPart(a,i,false,on,0D,()->stock.call(i,a,k,on));
    }
    @WrapOperation(method="onToggleOn",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/AttributeHelper;addPresenceSense(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$nativePresenceOn(LivingEntity a,double amount,Operation<Void> stock,ManasSkillInstance i,LivingEntity caster){
        ArcaneSenseToggles.phaserPart(a,i,true,true,amount,()->stock.call(a,amount));
    }
    @WrapOperation(method="onToggleOff",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/AttributeHelper;removePresenceSense(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$nativePresenceOff(LivingEntity a,double amount,Operation<Void> stock,ManasSkillInstance i,LivingEntity caster){
        ArcaneSenseToggles.phaserPart(a,i,true,false,amount,()->stock.call(a,amount));
    }
    @WrapMethod(method="onTick")
    private void aci$nativeTick(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ArcaneSenseToggles.phaserNativeTick(a,i,()->stock.call(i,a));
    }
    @WrapOperation(method="onTick",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$nativeUpkeep(LivingEntity a,double aura,double mp,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity caster){
        return ArcaneSenseToggles.phaserBill(a,i,aura,mp,()->stock.call(a,aura,mp));
    }
    @WrapOperation(method="onTick",require=1,
        at=@At(value="INVOKE",target="Lio/github/Memoires/mysticism/ability/skill/unique/PhaserSkill;onToggleOff(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$deferExactOff(@org.spongepowered.asm.mixin.injection.Coerce Object instance,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(!ArcaneSenseToggles.phaserDefersNativeOff(a,i))stock.call(instance,i,a);
    }
}
