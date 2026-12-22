package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.tensura.aci.NightmaresQueuedFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets=NightmaresQueuedFields.ACID,remap=false)
public abstract class ScopedPoisonAcidCastMixin implements NightmaresQueuedFields.AcidHook {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$noFallback(ServerLevel level,LivingEntity caster,double aim,Operation<Vec3> original,
                                ServerLevel methodLevel,ManasSkillInstance skill,LivingEntity actor,int mode){
        if(!NightmaresQueuedFields.scoped(caster,skill,mode))return original.call(level,caster,aim);
        var locked=NightmaresQueuedFields.lockedRay(caster,skill,mode,aim);
        return locked!=null&&NightmaresQueuedFields.experimentInput(caster,skill,mode)
            ?original.call(level,caster,aim):null;
    }
    private static final String START="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;startField(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;ILnet/minecraft/world/phys/Vec3;DI)V";
    @WrapOperation(method="cast",at=@At(value="INVOKE",target=START))
    private void aci$launch(ServerLevel level,LivingEntity caster,DamageSource source,int kind,Vec3 center,double radius,int duration,
                            Operation<Void> original,ServerLevel methodLevel,ManasSkillInstance skill,LivingEntity actor,
                            int mode,@Share("aci$rejected") LocalBooleanRef rejected){
        rejected.set(!NightmaresQueuedFields.launchPoison(kind,radius,caster,skill,mode,level,source,center,duration,
            ()->original.call(level,caster,source,kind,center,radius,duration)));
    }
    @Inject(method="cast",at=@At(value="INVOKE",target=START,shift=At.Shift.AFTER),cancellable=true)
    private void aci$onlyAcceptedFx(ServerLevel level,ManasSkillInstance skill,LivingEntity caster,int mode,CallbackInfo ci,
                                    @Share("aci$rejected") LocalBooleanRef rejected){
        if(rejected.get())ci.cancel();
    }
}
