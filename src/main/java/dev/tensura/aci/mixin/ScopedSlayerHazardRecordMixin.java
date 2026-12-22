package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSlayerHazards;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerHazards$Hazard",remap=false)
abstract class ScopedSlayerHazardRecordMixin implements ScopedSlayerHazards.Patch{
    @Shadow @Final ServerLevel level;
    @Shadow @Final Vec3 center;
    @Shadow @Final double radius;
    @Shadow @Final boolean radiation;
    @Shadow @Final UUID owner;
    @Shadow long until;
    @Unique private ScopedSlayerHazards.Lease aci$mark;
    public ServerLevel aci$world(){return level;}
    public Vec3 aci$point(){return center;}
    public double aci$radius(){return radius;}
    public boolean aci$radiation(){return radiation;}
    public UUID aci$caster(){return owner;}
    public long aci$until(){return until;}
    public ScopedSlayerHazards.Lease aci$lease(){return aci$mark;}
    public void aci$lease(ScopedSlayerHazards.Lease f){aci$mark=f;}
}
