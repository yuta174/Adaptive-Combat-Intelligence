package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic$Roar",remap=false)
public abstract class ScopedShadowDragonRoarRecord implements GrimoireBursts.DarkDragonRoar {
    @Unique private GrimoireBursts.Frame aci$scope;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ShadowDragonMagic.Cast cast;
    @Shadow @Final private long start;
    @Shadow @Final private float damage;
    public GrimoireBursts.Frame aci$darkDragon(){return aci$scope;}
    public void aci$darkDragon(GrimoireBursts.Frame f){aci$scope=f;}
    public ServerLevel aci$level(){return level;}
    public ShadowDragonMagic.Cast aci$cast(){return cast;}
    public long aci$start(){return start;}
    public float aci$damage(){return damage;}
}
