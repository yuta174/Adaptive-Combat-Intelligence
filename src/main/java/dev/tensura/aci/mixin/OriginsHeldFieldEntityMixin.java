package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.OriginsHeldFields;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.field.AreaField;
import java.util.UUID;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={
    "io.github.dranyas.trorigins.entity.field.DragonFactorField",
    "io.github.dranyas.trorigins.entity.field.DragonSpiritHakiField"
},remap=false)
abstract class OriginsHeldFieldEntityMixin implements OriginsHeldFields.ScopedField {
    @Unique private AreaField aci$body(){return (AreaField)(Object)this;}
    @WrapMethod(method="tick")
    private void aci$tick(Operation<Void> original){if(OriginsHeldFields.tick(aci$body()))original.call();}
    @WrapMethod(method="canHitEntity")
    private boolean aci$canHit(Entity t,Operation<Boolean> original){return OriginsHeldFields.allowed(aci$body(),t)&&original.call(t);}
    @WrapMethod(method="applyEffect")
    private void aci$scope(LivingEntity t,boolean pulse,Operation<Void> original){
        if(OriginsHeldFields.allowed(aci$body(),t))original.call(t,pulse);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$effect(LivingEntity t,MobEffectInstance e,UUID owner,ManasSkill i,int mode,Operation<Boolean> original){
        return OriginsHeldFields.allowed(aci$body(),t)&&original.call(t,e,owner,i,mode);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(Entity t,DamageSource ds,float d,DamageSource ds2,float d2,Operation<Boolean> original){
        return OriginsHeldFields.allowed(aci$body(),t)&&original.call(t,ds,d,ds2,d2);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/extra/HakiSkill;hakiPush(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)V"))
    private void aci$push(LivingEntity t,Entity a,ManasSkillInstance i,int mode,Operation<Void> original){
        if(OriginsHeldFields.allowed(aci$body(),t))original.call(t,a,i,mode);
    }
    @WrapOperation(method="getDragonFactor",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private static boolean aci$meter(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return OriginsHeldFields.payment(a,i,mode,true,()->original.call(a,i,mode));
    }
    @WrapOperation(method="getDragonFactor",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$insert(Level l,Entity e,Operation<Boolean> original){
        return OriginsHeldFields.insert(l,e,()->original.call(l,e));
    }
}
