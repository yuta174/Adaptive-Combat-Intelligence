package dev.tensura.aci.mixin;

import java.util.Map;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.NightmaresGeysers;
import dev.tensura.aci.NightmaresGrapples;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresGrappleMixin {
    @Shadow private static boolean enemy(LivingEntity caster,LivingEntity victim){throw new AssertionError();}

    @Inject(method="fireHook",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getGameTime()J"),cancellable=true)
    private static void aci$verifyNativeHit(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage,
                                            CallbackInfoReturnable<Boolean> cir,@Local(index=11) LivingEntity grabbed){
        if(NightmaresGrapples.trackedLaunch(caster)
            &&(grabbed==null||!NightmaresGrapples.targetMatches(caster,grabbed)||!enemy(caster,grabbed)))cir.setReturnValue(false);
    }

    @WrapOperation(method="fireHook",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$markHook(Map<?,?> states,Object key,Object record,Operation<Object> call,
                                       ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage){
        Object previous=call.call(states,key,record);
        NightmaresGrapples.attached(level,caster,record);
        return previous;
    }

    @WrapOperation(method="tickHooks",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms$Hook;until()J"))
    private static long aci$expireOldHook(@Coerce Object hook,Operation<Long> original){
        return NightmaresGrapples.active(hook)?original.call(hook):Long.MIN_VALUE;
    }
}
