package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic$Ball",remap=false)
public abstract class ScopedElementalDragonFireBallRecord implements GrimoireBursts.FireDragonBall {
    @Unique private GrimoireBursts.Frame aci$own;
    @Shadow @Final ServerLevel level;
    @Shadow @Final DragonSlayerKit.Striker striker;
    @Shadow Vec3 pos;
    @Shadow @Final Vec3 dir;
    @Shadow double traveled;
    public GrimoireBursts.Frame aci$ballScope(){return aci$own;}
    public void aci$ballScope(GrimoireBursts.Frame f){aci$own=f;}
    public DragonSlayerKit.Striker aci$ballStriker(){return striker;}
    public ServerLevel aci$ballWorld(){return level;}
    public Vec3 aci$ballPos(){return pos;}
    public Vec3 aci$ballDir(){return dir;}
    public double aci$ballTravel(){return traveled;}
}
