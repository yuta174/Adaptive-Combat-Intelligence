package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.fire.HellfireMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=HellfireMagic.class,remap=false)
public abstract class HellfireCastMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$beforeDebit(LivingEntity caster,ManasSkillInstance skill,int mode,Operation<Boolean> original){
        return !ScopedFields.prepare(caster,skill,mode)||original.call(caster,skill,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$selected(LivingEntity caster,double range,boolean first,boolean second,Operation<LivingEntity> original,
                                      @Local(argsOnly=true) ManasSkillInstance skill,
                                      @Local(argsOnly=true,ordinal=2) int mode,
                                      @Share("aci$ray") LocalBooleanRef accepted){
        var target=ScopedFields.select(caster,skill,mode,original.call(caster,range,first,second));
        accepted.set(target!=null);
        return target;
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$spawn(Level level,Entity entity,Operation<Boolean> original,
                             @Local(argsOnly=true) ManasSkillInstance skill,
                             @Local(argsOnly=true) LivingEntity caster,
                             @Local(argsOnly=true,ordinal=2) int mode,
                             @Share("aci$ray") LocalBooleanRef accepted){
        return ScopedFields.spawn(level,entity,caster,skill,mode,accepted.get(),()->original.call(level,entity));
    }
}
