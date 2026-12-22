package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.BlackLightningPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import dev.tensura.aci.MysticLightningRoutes;
import org.spongepowered.asm.mixin.Pseudo;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=MysticLightningRoutes.D,remap=false)
abstract class MysticDischargePressMixin implements MysticLightningRoutes.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!BlackLightningPress.claim(actor,skill,key,mode))ci.cancel();
    }

    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity caster,ManasSkillInstance instance,int onMode,Operation<Boolean> original,
                              ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(BlackLightningPress.scoped(actor)&&(caster!=actor||instance!=skill||onMode!=mode))return true;
        return BlackLightningPress.debit(actor,skill,key,mode,()->original.call(caster,instance,onMode));
    }

    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$selection(LivingEntity caster,double range,boolean first,boolean second,Operation<LivingEntity> original,
                                      ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return BlackLightningPress.select(actor,skill,key,mode,range,first,second,
            ()->original.call(caster,range,first,second));
    }

    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level level,Entity entity,Operation<Boolean> original,
                               ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return BlackLightningPress.spawn(level,entity,actor,skill,key,mode,()->original.call(level,entity));
    }

}
