package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.OrbitArt;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ShotArt;
import dev.tensura.aci.ScopedGravityGodOrbit;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedGravityGodOrbit.PKG+"SlayerForms$Orbit",remap=false)
abstract class ScopedGravityGodOrbitRecordMixin implements ScopedGravityGodOrbit.OrbitBody {
    @Shadow @Final ServerLevel level;
    @Shadow @Final SlayerArts.Striker striker;
    @Shadow @Final OrbitArt art;
    @Shadow @Final ShotArt shot;
    @Shadow @Final long until;
    @Shadow long next;
    @Shadow int stones;
    public ServerLevel aci$world(){return level;}
    public SlayerArts.Striker aci$striker(){return striker;}
    public OrbitArt aci$art(){return art;}
    public ShotArt aci$shot(){return shot;}
    public long aci$until(){return until;}
    public long aci$next(){return next;}
    public int aci$stones(){return stones;}
}
