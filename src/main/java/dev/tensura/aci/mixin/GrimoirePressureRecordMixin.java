package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire$Zone",remap=false)
public abstract class GrimoirePressureRecordMixin implements GrimoireBursts.PressureRecord {
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private double radius;
    @Unique private GrimoireBursts.Frame aci$pressure;
    public GrimoireBursts.Frame aci$pressure(){return aci$pressure;}
    public void aci$pressure(GrimoireBursts.Frame f){aci$pressure=f;}
    public LivingEntity aci$caster(){return caster;}
    public ServerLevel aci$level(){return level;}
    public Vec3 aci$center(){return center;}
    public double aci$radius(){return radius;}
}
