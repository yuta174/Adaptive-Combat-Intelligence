package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.StarlightCones;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={
    "com.github.propheticeclipse.tensurastarlight.ability.skill.unique.EchoEnduresSkill",
    "com.github.propheticeclipse.tensurastarlight.ability.skill.unique.LightRemainsSkill",
    "com.github.propheticeclipse.tensurastarlight.ability.skill.unique.evolvedUnique.VestigesOfEidolonsSkill"
},remap=false)
abstract class StarlightConesMixin implements StarlightCones.Scoped {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(StarlightCones.enter(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$query(Level l,Class<LivingEntity> type,AABB area,Predicate<LivingEntity> pred,
         Operation<List<LivingEntity>> original,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return StarlightCones.select(l,a,i,mode,original.call(l,type,area,pred));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hurt(LivingEntity target,DamageSource ds,float amount,Operation<Boolean> original,
                            ManasSkillInstance i,LivingEntity a,int key,int mode){
        return StarlightCones.damage(a,i,mode,target,ds,amount)&&original.call(target,ds,amount);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$apply(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int skMode,
                             Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return StarlightCones.effect(a,i,mode,t,e,source,skill,skMode)&&original.call(t,e,source,skill,skMode);
    }
}
