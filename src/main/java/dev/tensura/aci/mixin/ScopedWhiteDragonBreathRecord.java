package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic$Breath",remap=false)
public abstract class ScopedWhiteDragonBreathRecord implements GrimoireBursts.WhiteBreath {
    @Unique private GrimoireBursts.Frame aci$scope;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private WhiteDragonMagic.Cast cast;
    @Shadow @Final private long start;
    @Shadow @Final private float perPulse;
    public GrimoireBursts.Frame aci$whiteBreath(){return aci$scope;}
    public void aci$whiteBreath(GrimoireBursts.Frame frame){aci$scope=frame;}
    public ServerLevel aci$level(){return level;}
    public WhiteDragonMagic.Cast aci$cast(){return cast;}
    public long aci$start(){return start;}
    public float aci$perPulse(){return perPulse;}
}
