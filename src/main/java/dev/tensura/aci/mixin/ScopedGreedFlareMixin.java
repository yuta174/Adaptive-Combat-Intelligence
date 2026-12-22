package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSoulOffense;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedSoulOffense.GREED,remap=false)
abstract class ScopedGreedFlareMixin implements ScopedSoulOffense.FlareHook {
    @WrapMethod(method="onPressed")
    private void aci$hostileFlareOnly(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> nativePress){
        ScopedSoulOffense.flare(i,a,key,mode,()->nativePress.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",ordinal=1,target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$strictFlareRay(LivingEntity a,double range,boolean flag,Operation<LivingEntity> stock){
        return ScopedSoulOffense.target(a,stock.call(a,range,flag));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",ordinal=0,target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$rejectAllyBranch(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedSoulOffense.payFlare(a,ap,mp,false,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",ordinal=1,target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$actualHostileFlareCost(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedSoulOffense.payFlare(a,ap,mp,true,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeFlareDamage(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedSoulOffense.damage(a,t,d,n,()->stock.call(t,d,n));
    }
}
