package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.SchoolControl;
import dev.tensura.aci.SlayerRushes;
import dev.tensura.aci.SlayerChannels;
import dev.tensura.aci.SlayerZones;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerWards",remap=false)
abstract class SlayerWardQuietHitMixin {
    @WrapMethod(method="onHit")
    private static void aci$wardIsolation(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Void> stock){
        if(SlayerRushes.quietWardHit(k,t)&&SlayerZones.quietWardHit(k,t)&&SchoolControl.quietWardHit(k,t)&&SlayerChannels.quietWardHit(k,t))
            stock.call(k,t,damage);
    }
}
