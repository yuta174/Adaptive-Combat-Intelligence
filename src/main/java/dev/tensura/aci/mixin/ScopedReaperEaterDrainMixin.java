package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedSoulOffense;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.event.TensuraEntityEvents.EnergyDrainEvent;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(value=EnergyHelper.class,remap=false)
abstract class ScopedReaperEaterDrainMixin {
    @WrapOperation(method="drainEnergy",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/event/TensuraEntityEvents$EnergyDrainEvent;drain(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;)Ldev/architectury/event/EventResult;"))
    private static EventResult aci$freezeExactNativeDrainOffer(EnergyDrainEvent e,LivingEntity t,Entity a,Changeable<EnergyHelper.DrainType> d,
            Changeable<EnergyHelper.GainType> g,Changeable<Double> n,Changeable<Boolean> h,Operation<EventResult> stock){
        return ScopedSoulOffense.eaterDrainEvent(t,a,d,g,n,h,()->stock.call(e,t,a,d,g,n,h));
    }
}
