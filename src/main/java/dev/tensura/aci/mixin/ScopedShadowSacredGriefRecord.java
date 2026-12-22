package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.github.hvnbael.trnightmare.entity.shadow.ShadowCloneEntity;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedShadowSacredGrief;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic$Grief",remap=false)
abstract class ScopedShadowSacredGriefRecord implements ScopedShadowSacredGrief.Body {
    @Unique private ScopedShadowSacredGrief.Lease aci$lease;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ShadowDragonMagic.Cast cast;
    @Shadow @Final private LivingEntity target;
    @Shadow @Final private List<ShadowCloneEntity> clones;
    @Shadow @Final private long start;
    @Shadow @Final private float cloneDamage;
    @Shadow @Final private float finalDamage;
    @Shadow @Final private long seed;
    @Shadow private int struck;
    @Shadow private boolean merged;
    public ScopedShadowSacredGrief.Lease aci$scope(){return aci$lease;}
    public void aci$scope(ScopedShadowSacredGrief.Lease l){aci$lease=l;}
    public ServerLevel aci$world(){return level;}
    public ShadowDragonMagic.Cast aci$cast(){return cast;}
    public LivingEntity aci$foe(){return target;}
    public List<ShadowCloneEntity> aci$puppets(){return clones;}
    public long aci$start(){return start;}
    public float aci$part(){return cloneDamage;}
    public float aci$final(){return finalDamage;}
    public long aci$seed(){return seed;}
    public int aci$struck(){return struck;}
    public boolean aci$merged(){return merged;}
}
