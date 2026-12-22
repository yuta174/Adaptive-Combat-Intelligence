package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import dev.tensura.aci.ScopedLavaAssault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedLavaAssault.L+"LavaMagic$Fist",remap=false)
abstract class ScopedLavaAssaultFist implements ScopedLavaAssault.FistBody{
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LavaMagic.Striker striker;
    @Shadow @Final private Vec3 dir;
    @Shadow @Final private double speed,range;
    @Shadow private Vec3 pos;
    @Shadow private double traveled;
    @Unique private ScopedLavaAssault.Frame aci$mark;
    @Override public ScopedLavaAssault.Frame aci$hazard(){return aci$mark;}
    @Override public void aci$hazard(ScopedLavaAssault.Frame f){aci$mark=f;}
    @Override public ServerLevel aci$world(){return level;}
    @Override public LavaMagic.Striker aci$striker(){return striker;}
    @Override public Vec3 aci$point(){return pos;}
    @Override public Vec3 aci$direction(){return dir;}
    @Override public double aci$speed(){return speed;}
    @Override public double aci$range(){return range;}
    @Override public double aci$traveled(){return traveled;}
}
