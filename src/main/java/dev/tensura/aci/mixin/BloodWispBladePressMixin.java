package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.BloodWispBlade;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simplygray.tensuraaddon.skill.BloodBladeSkill",remap=false)
abstract class BloodWispBladePressMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$admit(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo c){
        if(!BloodWispBlade.enter(i,a,key,mode))c.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativePayment(LivingEntity a,DamageSource d,float amount,Operation<Boolean> nativeHurt){
        return BloodWispBlade.pay(a,d,amount,()->nativeHurt.call(a,d,amount));
    }
    @Inject(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"),cancellable=true)
    private void aci$preCommit(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo c){
        if(!BloodWispBlade.commit(i,a))c.cancel();
    }
    @WrapOperation(method="shootBlade",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$scope(Level l,Entity e,Operation<Boolean> nativeSpawn,@Local(argsOnly=true) LivingEntity actor){
        return BloodWispBlade.spawn(l,e,actor,()->nativeSpawn.call(l,e));
    }
}
