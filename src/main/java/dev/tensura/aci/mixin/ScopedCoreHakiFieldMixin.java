package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.OriginsHeldFields;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.field.haki.HakiField;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=HakiField.class,remap=false)
abstract class ScopedCoreHakiFieldMixin implements OriginsHeldFields.ScopedField {
    @WrapMethod(method="canHitEntity")
    private boolean aci$original(Entity t,Operation<Boolean> op){
        return OriginsHeldFields.allowed((HakiField)(Object)this,t)&&op.call(t);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$originalFear(LivingEntity t,MobEffectInstance e,UUID source,ManasSkill ability,int mode,Operation<Boolean> op){
        return OriginsHeldFields.baseFear((HakiField)(Object)this,t,e,source,ability,mode,()->op.call(t,e,source,ability,mode));
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/extra/HakiSkill;hakiPush(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)V"))
    private void aci$originalPush(LivingEntity t,Entity a,ManasSkillInstance i,int amp,Operation<Void> op){
        OriginsHeldFields.basePush((HakiField)(Object)this,t,()->op.call(t,a,i,amp));
    }
    @WrapOperation(method="getHaki",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private static boolean aci$factoryPayment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
        return OriginsHeldFields.payment(a,i,mode,true,()->op.call(a,i,mode));
    }
    @WrapOperation(method="getHaki",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$ownNativeField(Level l,Entity e,Operation<Boolean> op){
        return OriginsHeldFields.insert(l,e,()->op.call(l,e));
    }
}
