package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresWoodBind;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodBinds",remap=false)
public abstract class NightmaresWoodBindMixin {
    @Shadow @Final private static Map<UUID,?> BINDS;

    @Inject(method="bind",at=@At("HEAD"),cancellable=true)
    private static void aci$validate(LivingEntity caster,LivingEntity target,int duration,boolean burns,boolean fx,
                                     CallbackInfoReturnable<Integer> cir){
        if(!NightmaresWoodBind.accept(caster,target,duration))cir.setReturnValue(0);
    }

    @Inject(method="bind",at=@At("RETURN"))
    private static void aci$record(LivingEntity caster,LivingEntity target,int duration,boolean burns,boolean fx,
                                   CallbackInfoReturnable<Integer> cir){
        NightmaresWoodBind.started(caster,target,duration,cir.getReturnValueI(),BINDS.get(target.getUUID()));
    }

    @Redirect(method="tickAll",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"))
    private static boolean aci$validateLifetime(LivingEntity target){
        return target.isAlive()&&NightmaresWoodBind.active(target,BINDS.get(target.getUUID()));
    }
}
