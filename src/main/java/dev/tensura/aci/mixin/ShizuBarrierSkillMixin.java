package dev.tensura.aci.mixin;
import dev.tensura.aci.ShizuArrowBarrier;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.RangedBarrierSkill;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=RangedBarrierSkill.class,remap=false)
abstract class ShizuBarrierSkillMixin {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> orig){
        return ShizuArrowBarrier.bill(a,i,mode,()->orig.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$lease(Level l,Entity e,Operation<Boolean> orig,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ShizuArrowBarrier.spawn(l,e,a,i,()->orig.call(l,e));
    }
}
