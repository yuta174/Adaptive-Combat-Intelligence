package dev.tensura.aci.mixin;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.HachimanCore",remap=false)
public interface NightmareSheatheBanks{
    @Accessor("BANKS") static Map<UUID,Map<UUID,?>> aci$banks(){throw new AssertionError("Mixin was not applied");}
}
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.hachiman.HachimanCore$Bank",remap=false)
interface NightmareSheatheBankEntry extends dev.tensura.aci.NightmareStatePress.BankEntry{
    @Override @Accessor("pending") double aci$pending();
    @Override @Accessor("last") long aci$last();
}
