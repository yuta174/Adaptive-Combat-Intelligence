package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import dev.tensura.aci.ScopedLavaAssault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets=ScopedLavaAssault.L+"LavaMagic$Pool",remap=false)
abstract class ScopedLavaAssaultPool implements ScopedLavaAssault.PoolBody{
    @Shadow public abstract ServerLevel level();
    @Shadow public abstract LavaMagic.Striker striker();
    @Shadow public abstract Vec3 center();
    @Shadow public abstract long start();
    @Shadow public abstract long until();
    @Shadow public abstract double radius();
    @Unique private ScopedLavaAssault.Frame aci$eruptionChild;
    @Override public ScopedLavaAssault.Frame aci$hazard(){return aci$eruptionChild;}
    @Override public void aci$hazard(ScopedLavaAssault.Frame f){aci$eruptionChild=f;}
    @Override public ServerLevel aci$world(){return level();}
    @Override public LavaMagic.Striker aci$striker(){return striker();}
    @Override public Vec3 aci$point(){return center();}
    @Override public long aci$start(){return start();}
    @Override public long aci$until(){return until();}
    @Override public double aci$radius(){return radius();}
}
