package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedShadowDragonCrash;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic$Crash",remap=false)
abstract class ScopedShadowDragonCrashRecord implements ScopedShadowDragonCrash.Body {
    @Unique private ScopedShadowDragonCrash.Lease aci$lease;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ShadowDragonMagic.Cast cast;
    @Shadow @Final private LivingEntity target;
    @Shadow @Final private Vec3 from;
    @Shadow @Final private long start;
    @Shadow @Final private float damage;
    @Shadow @Final private float splash;
    @Shadow private Vec3 end;
    public ScopedShadowDragonCrash.Lease aci$scope(){return aci$lease;}
    public void aci$scope(ScopedShadowDragonCrash.Lease lease){aci$lease=lease;}
    public ServerLevel aci$world(){return level;}
    public ShadowDragonMagic.Cast aci$cast(){return cast;}
    public LivingEntity aci$foe(){return target;}
    public Vec3 aci$from(){return from;}
    public Vec3 aci$end(){return end;}
    public long aci$start(){return start;}
    public float aci$damage(){return damage;}
    public float aci$splash(){return splash;}
}
