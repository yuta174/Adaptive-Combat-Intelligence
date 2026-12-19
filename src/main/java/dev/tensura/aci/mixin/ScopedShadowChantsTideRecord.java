package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW+"ShadowMagic$Tide",remap=false)
public abstract class ScopedShadowChantsTideRecord implements GrimoireBursts.ShadowField {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ShadowMagic.Hit hit;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private double radius;
    @Shadow @Final private long until;
    @Unique private GrimoireBursts.Frame aci$scope;
    public GrimoireBursts.Frame aci$pressure(){return aci$scope;}
    public void aci$pressure(GrimoireBursts.Frame f){aci$scope=f;}
    public ServerLevel aci$level(){return level;}
    public LivingEntity aci$caster(){return hit.caster();}
    public Vec3 aci$center(){return center;}
    public double aci$radius(){return radius;}
    public long aci$until(){return until;}
    public ShadowMagic.Hit aci$hit(){return hit;}
}
