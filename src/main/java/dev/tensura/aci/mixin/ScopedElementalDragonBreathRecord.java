package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic$Breath",remap=false)
public abstract class ScopedElementalDragonBreathRecord implements GrimoireBursts.FireDragonBreath {
    @Unique private GrimoireBursts.Frame aci$scope;
    @Shadow @Final ServerLevel level;
    @Shadow @Final DragonSlayerKit.Striker striker;
    @Shadow @Final long start;
    @Shadow @Final int duration;
    @Shadow @Final int pulseTicks;
    @Shadow @Final double length;
    @Shadow @Final double half;
    @Shadow @Final float perPulse;
    @Shadow @Final int maxHits;
    @Shadow @Final float burn;
    @Shadow @Final double knockback;
    @Shadow @Final boolean lotus;
    public GrimoireBursts.Frame aci$elementalCast(){return aci$scope;}
    public void aci$elementalCast(GrimoireBursts.Frame f){aci$scope=f;}
    public DragonSlayerKit.Striker aci$striker(){return striker;}
    public ServerLevel aci$level(){return level;}
    public long aci$start(){return start;}
    public int aci$span(){return duration;}
    public int aci$interval(){return pulseTicks;}
    public double aci$length(){return length;}
    public double aci$half(){return half;}
    public float aci$damage(){return perPulse;}
    public int aci$maxHits(){return maxHits;}
    public float aci$burn(){return burn;}
    public double aci$knockback(){return knockback;}
    public boolean aci$lotus(){return lotus;}
}
