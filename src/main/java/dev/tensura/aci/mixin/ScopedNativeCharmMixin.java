package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeMindPress;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.intrinsic.CharmSkill;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=CharmSkill.class,remap=false)
abstract class ScopedNativeCharmMixin {
    @WrapMethod(method="onPressed")
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        ScopedNativeMindPress.entry(i,a,key,mode,()->original.call(i,a,key,mode));
    }
    @WrapOperation(method="charm",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;",ordinal=0))
    private static LivingEntity aci$ray(LivingEntity a,double range,boolean hitFluid,Operation<LivingEntity> original){
        return ScopedNativeMindPress.nativeRay(a,()->original.call(a,range,hitFluid));
    }
    @WrapOperation(method="charm",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z",ordinal=0))
    private static boolean aci$effect(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int mode,Operation<Boolean> original){
        return ScopedNativeMindPress.install(t,e,a,skill,mode,()->original.call(t,e,a,skill,mode));
    }
    @WrapOperation(method="charm",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setTemporaryOwner(Ljava/util/UUID;)V",ordinal=1))
    private static void aci$owner(IExistence status,UUID id,Operation<Void> original,ManasSkillInstance i,LivingEntity a,int mode){
        ScopedNativeMindPress.owner(a,status,id,()->original.call(status,id));
    }
    @WrapOperation(method="charm",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z",ordinal=0))
    private static boolean aci$debit(LivingEntity a,double aura,double mp,Operation<Boolean> original){
        return ScopedNativeMindPress.charmDebit(a,aura,mp,()->original.call(a,aura,mp));
    }
    @WrapOperation(method="charm",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z",ordinal=1))
    private static boolean aci$denyNeutral(LivingEntity a,double aura,double mp,Operation<Boolean> original){
        return ScopedNativeMindPress.neutralDebit(a,()->original.call(a,aura,mp));
    }
}
