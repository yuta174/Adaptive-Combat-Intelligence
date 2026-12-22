package dev.tensura.aci.mixin;
import java.util.Set;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ConeArt;
import dev.tensura.aci.ScopedArcaneBeams;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms$Cone",remap=false)
abstract class ScopedArcaneBeamConeRecordMixin implements ScopedArcaneBeams.Cone {
    @Accessor("level") public abstract ServerLevel aci$world();
    @Accessor("striker") public abstract SlayerArts.Striker aci$striker();
    @Accessor("art") public abstract ConeArt aci$coneShape();
    @Accessor("start") public abstract long aci$start();
    @Accessor("marked") public abstract Set<Integer> aci$struck();
    @Unique private ScopedArcaneBeams.Lease aci$scope;
    public ScopedArcaneBeams.Lease aci$lease(){return aci$scope;}
    public void aci$lease(ScopedArcaneBeams.Lease value){aci$scope=value;}
}
