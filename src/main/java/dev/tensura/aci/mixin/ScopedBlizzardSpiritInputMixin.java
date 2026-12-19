package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBlizzardFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import io.github.manasmods.tensura.ability.magic.spiritual.water.BlizzardMagic;
@Mixin(value=BlizzardMagic.class,remap=false)
abstract class ScopedBlizzardSpiritInputMixin {
    @WrapOperation(method={"onPressed","onHeld","onRelease"},require=3,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/magic/spiritual/water/BlizzardMagic;hasBlizzard(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$neverAdoptOrOperateIncumbent(BlizzardMagic skill,LivingEntity a,Operation<Boolean> original){
        return ScopedBlizzardFields.activeNativeBlizzard(a,original.call(skill,a));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
    private boolean aci$noPaidIcicleSidePath(LivingEntity a,ManasSkillInstance i,int mode,float fraction,Operation<Boolean> original){
        return ScopedBlizzardFields.forbiddenAncillary(a,()->original.call(a,i,mode,fraction));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$trueNativeSpiritDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedBlizzardFields.spiritDebit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$onlyActualFollowingBlizzard(Level w,Entity e,Operation<Boolean> original){
        return ScopedBlizzardFields.body(w,e,true,()->original.call(w,e));
    }
}
