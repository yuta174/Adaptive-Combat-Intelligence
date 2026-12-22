package dev.tensura.aci.mixin;

import dev.tensura.aci.GrimoireCoffin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire",remap=false)
abstract class GrimoireSealObserverMixin {
    @Inject(method="seal",at=@At("RETURN"))
    private static void aci$recordNativeSeal(ServerLevel level,LivingEntity target,int duration,CallbackInfo ignored){
        GrimoireCoffin.observe(level,target,duration);
    }
}
