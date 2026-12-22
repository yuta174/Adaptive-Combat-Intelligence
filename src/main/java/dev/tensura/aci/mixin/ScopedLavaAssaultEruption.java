package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import dev.tensura.aci.ScopedLavaAssault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets=ScopedLavaAssault.L+"LavaMagic$Eruption",remap=false)
abstract class ScopedLavaAssaultEruption implements ScopedLavaAssault.EruptionBody{
    @Shadow public abstract ServerLevel level();
    @Shadow public abstract LavaMagic.Striker striker();
    @Shadow public abstract Vec3 center();
    @Shadow public abstract long at();
    @Unique private ScopedLavaAssault.Frame aci$eruption;
    @Override public ScopedLavaAssault.Frame aci$hazard(){return aci$eruption;}
    @Override public void aci$hazard(ScopedLavaAssault.Frame f){aci$eruption=f;}
    @Override public ServerLevel aci$world(){return level();}
    @Override public LavaMagic.Striker aci$striker(){return striker();}
    @Override public Vec3 aci$point(){return center();}
    @Override public long aci$at(){return at();}
}
