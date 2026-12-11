package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CurseBindMagic;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=CurseBindMagic.class,remap=false)
public abstract class CurseBindCastMixin {
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$beforeDebit(LivingEntity caster,ManasSkillInstance skill,int mode){
        return !ScopedFields.prepare(caster,skill,mode)||EnergyHelper.isOutOfEnergy(caster,skill,mode);
    }
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$selected(LivingEntity caster,double range,boolean first,boolean second,
                                      ManasSkillInstance skill,LivingEntity actor,int duration,int number,int mode){
        return ScopedFields.select(actor,skill,mode,ObjectSelectionHelper.getTargetingEntity(caster,range,first,second));
    }
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$spawn(Level level,Entity entity,ManasSkillInstance skill,LivingEntity actor,int duration,int number,int mode){
        return ScopedFields.spawn(level,entity,actor,skill,mode,true);
    }
}
