package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeMindPress;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.unique.BewilderSkill;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=BewilderSkill.class,remap=false)
abstract class ScopedNativeBewilderMixin {
    @WrapMethod(method="onPressed")
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        ScopedNativeMindPress.entry(i,a,key,mode,()->original.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;",ordinal=0))
    private LivingEntity aci$ray(LivingEntity a,double range,boolean hitFluid,Operation<LivingEntity> original){
        return ScopedNativeMindPress.nativeRay(a,()->original.call(a,range,hitFluid));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z",ordinal=0))
    private boolean aci$effect(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int mode,Operation<Boolean> original){
        return ScopedNativeMindPress.install(t,e,a,skill,mode,()->original.call(t,e,a,skill,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setTemporaryOwner(Ljava/util/UUID;)V",ordinal=1))
    private void aci$owner(IExistence status,UUID id,Operation<Void> original,ManasSkillInstance i,LivingEntity a,int key,int mode){
        ScopedNativeMindPress.owner(a,status,id,()->original.call(status,id));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z",ordinal=0))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedNativeMindPress.bewilderDebit(a,i,mode,()->original.call(a,i,mode));
    }
}
