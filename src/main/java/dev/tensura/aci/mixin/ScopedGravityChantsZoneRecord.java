package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"GravityMagic$Zone",remap=false)
public abstract class ScopedGravityChantsZoneRecord implements GrimoireBursts.GravityField {
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private double radius;
    @Shadow @Final private long until;
    @Unique private GrimoireBursts.Frame aci$pressure;
    public GrimoireBursts.Frame aci$pressure(){return aci$pressure;}
    public void aci$pressure(GrimoireBursts.Frame frame){aci$pressure=frame;}
    public LivingEntity aci$caster(){return caster;}
    public ServerLevel aci$level(){return level;}
    public Vec3 aci$center(){return center;}
    public double aci$radius(){return radius;}
    public long aci$until(){return until;}
}
