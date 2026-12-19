package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import dev.tensura.aci.*;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedSkyDrill.PKG+"SkyDragonMagic$Drill",remap=false)
abstract class ScopedSkyDrillRecord implements ScopedSkyDrill.Body {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private DragonSlayerKit.Striker striker;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private long start;
    @Shadow @Final private Map<Integer,?> lifted;
    @Shadow @Final private Map<Integer,?> dealt;
    @Unique private GrimoireBursts.Frame aci$frame;
    @Unique private ScopedSkyDrill.State aci$state;
    public GrimoireBursts.Frame aci$skyStrike(){return aci$frame;}
    public void aci$skyStrike(GrimoireBursts.Frame f){aci$frame=f;}
    public ServerLevel aci$skyWorld(){return level;}
    public DragonSlayerKit.Striker aci$skyStriker(){return striker;}
    public long aci$skyStart(){return start;}
    public Vec3 aci$drillCenter(){return center;}
    public Map<Integer,?> aci$drillLifted(){return lifted;}
    public Map<Integer,?> aci$drillDealt(){return dealt;}
    public ScopedSkyDrill.State aci$drillState(){return aci$state;}
    public void aci$drillState(ScopedSkyDrill.State s){aci$state=s;}
}
