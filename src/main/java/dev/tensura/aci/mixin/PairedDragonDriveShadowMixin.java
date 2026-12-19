package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.DragonForceModes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic",remap=false)
abstract class PairedDragonDriveShadowMixin {
    @WrapMethod(method="speed")
    private static void aci$ownSpeed(LivingEntity a,boolean on,Operation<Void> speed){
        DragonForceModes.driveSpeed(a,on,true,()->speed.call(a,on));
    }
    @WrapMethod(method="dodge")
    private static boolean aci$originalSource(LivingEntity a,DamageSource d,Operation<Boolean> chance){
        return DragonForceModes.driveDodge(a,d)&&chance.call(a,d);
    }
}
