package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.BUBBLE+"BubbleMagic$Shot",remap=false)
public abstract class ScopedBubbleFieldsShotRecord implements GrimoireBursts.BubbleShot {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private BubbleMagic.Hit hit;
    @Shadow private Vec3 pos;
    @Shadow @Final private Vec3 dir;
    @Shadow @Final private double speed;
    @Shadow @Final private double range;
    @Shadow @Final private float damage;
    @Unique private GrimoireBursts.Frame aci$scope;
    public GrimoireBursts.Frame aci$shot(){return aci$scope;}
    public void aci$shot(GrimoireBursts.Frame f){aci$scope=f;}
    public ServerLevel aci$level(){return level;}
    public BubbleMagic.Hit aci$hit(){return hit;}
    public Vec3 aci$position(){return pos;}
    public Vec3 aci$direction(){return dir;}
    public double aci$speed(){return speed;}
    public double aci$reach(){return range;}
    public float aci$damage(){return damage;}
}
