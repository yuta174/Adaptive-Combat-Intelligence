package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"GravityMagic$Bullet",remap=false)
public abstract class ScopedGravityChantsBulletRecord implements GrimoireBursts.GravityProjectile {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private DamageSource source;
    @Shadow @Final private boolean rock;
    @Shadow private Vec3 pos;
    @Shadow @Final private Vec3 dir;
    @Shadow @Final private double speed;
    @Shadow @Final private double range;
    @Shadow @Final private float damage;
    @Unique private GrimoireBursts.Frame aci$graviton;
    public GrimoireBursts.Frame aci$graviton(){return aci$graviton;}
    public void aci$graviton(GrimoireBursts.Frame f){aci$graviton=f;}
    public ServerLevel aci$level(){return level;}
    public LivingEntity aci$caster(){return caster;}
    public DamageSource aci$source(){return source;}
    public boolean aci$rock(){return rock;}
    public Vec3 aci$position(){return pos;}
    public Vec3 aci$direction(){return dir;}
    public double aci$speed(){return speed;}
    public double aci$reach(){return range;}
    public float aci$damage(){return damage;}
}
