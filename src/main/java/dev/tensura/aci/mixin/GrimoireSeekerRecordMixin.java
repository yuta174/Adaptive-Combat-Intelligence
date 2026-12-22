package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets={
 "com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers$Seeker",
 "com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers$Orbit"
},remap=false)
public abstract class GrimoireSeekerRecordMixin implements GrimoireBursts.FlightRecord {
    @Unique private GrimoireBursts.Frame aci$flight;
    public GrimoireBursts.Frame aci$flight(){return aci$flight;}
    public void aci$flight(GrimoireBursts.Frame f){aci$flight=f;}
}
