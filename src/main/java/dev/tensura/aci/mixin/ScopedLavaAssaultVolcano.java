package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import dev.tensura.aci.ScopedLavaAssault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedLavaAssault.L+"LavaMagic$Volcano",remap=false)
abstract class ScopedLavaAssaultVolcano implements ScopedLavaAssault.VolcanoBody{
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LavaMagic.Striker striker;
    @Shadow @Final private Vec3 center,vent;
    @Shadow @Final private double radius;
    @Shadow @Final private int fall;
    @Shadow @Final private long[] landAt;
    @Shadow @Final private Vec3[] impacts;
    @Unique private ScopedLavaAssault.Frame aci$mark;
    @Override public ScopedLavaAssault.Frame aci$hazard(){return aci$mark;}
    @Override public void aci$hazard(ScopedLavaAssault.Frame f){aci$mark=f;}
    @Override public ServerLevel aci$world(){return level;}
    @Override public LavaMagic.Striker aci$striker(){return striker;}
    @Override public Vec3 aci$point(){return center;}
    @Override public Vec3 aci$vent(){return vent;}
    @Override public int aci$fall(){return fall;}
    @Override public double aci$radius(){return radius;}
    @Override public long[] aci$times(){return landAt;}
    @Override public Vec3[] aci$impacts(){return impacts;}
}
