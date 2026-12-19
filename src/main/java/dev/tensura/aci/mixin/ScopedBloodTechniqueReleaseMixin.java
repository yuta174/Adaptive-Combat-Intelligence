package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBloodTechniques;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.ChantedBloodTechniqueMagic",remap=false)
abstract class ScopedBloodTechniqueReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,Operation<Void> original){
        if(ScopedBloodTechniques.enter(a,i,key,held,mode))original.call(i,a,held,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$mp(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedBloodTechniques.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodCost;pay(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private boolean aci$hp(LivingEntity a,float hp,Operation<Boolean> original){
        return ScopedBloodTechniques.hp(a,hp,()->original.call(a,hp));
    }
}
