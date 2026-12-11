package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.HeavySlashPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.battlewill.melee.HeavySlashArt;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=HeavySlashArt.class,remap=false)
abstract class HeavySlashPressMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance s,LivingEntity a,int k,int m,CallbackInfo ci){
        if(!HeavySlashPress.claim(a,s,k,m))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance s,int m,Operation<Boolean> original,
                             ManasSkillInstance chosen,LivingEntity actor,int key,int mode){
        if(HeavySlashPress.scoped(actor)&&(a!=actor||s!=chosen||m!=mode))return true;
        return HeavySlashPress.debit(a,s,key,m,()->original.call(a,s,m));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$target(LivingEntity a,double r,boolean through,Operation<LivingEntity> original){
        return HeavySlashPress.target(a,()->original.call(a,r,through));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original,
                            ManasSkillInstance s,LivingEntity a,int k,int m){
        if(HeavySlashPress.scoped(a)&&source.getEntity()!=a)return false;
        return HeavySlashPress.hit(a,target,damage,()->original.call(target,source,damage));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"),require=2)
    private void aci$noFallbackMastery(ManasSkillInstance skill,LivingEntity actor,Operation<Void> original){
        if(HeavySlashPress.mastery(actor,skill))original.call(skill,actor);
    }
    @Inject(method="slash",at=@At("HEAD"),cancellable=true)
    private void aci$neverScopeArea(LivingEntity actor,Level level,float reach,ManasSkillInstance s,int mode,CallbackInfo ci){
        if(HeavySlashPress.scoped(actor))ci.cancel();
    }
}
