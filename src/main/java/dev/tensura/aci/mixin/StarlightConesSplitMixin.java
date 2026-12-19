package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.StarlightCones;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.propheticeclipse.tensurastarlight.ability.skill.unique.evolvedUnique.VestigesOfEidolonsSkill",remap=false)
abstract class StarlightConesSplitMixin {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtSplit(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$split(Entity t,DamageSource ds,float first,DamageSource ds2,float second,Operation<Boolean> original,
                              ManasSkillInstance i,LivingEntity a,int key,int mode){
        return StarlightCones.split(a,i,mode,t,ds,first,ds2,second,
            ()->original.call(t,ds,first,ds2,second));
    }
}
