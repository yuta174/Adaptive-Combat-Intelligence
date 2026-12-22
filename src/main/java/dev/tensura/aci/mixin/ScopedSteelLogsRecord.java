package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import dev.tensura.aci.ScopedChantedSteel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets=ScopedChantedSteel.LOGS,remap=false)
abstract class ScopedSteelLogsRecord implements ScopedChantedSteel.LogData {
    @Shadow @Final private DragonSlayerKit.Striker striker;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Vec3 origin,forward;
    @Shadow @Final private long start;
    @Unique private ScopedChantedSteel.Lease aci$owned;
    @Override public ScopedChantedSteel.Lease aci$steelLease(){return aci$owned;}
    @Override public void aci$steelLease(ScopedChantedSteel.Lease lease){aci$owned=lease;}
    @Override public LivingEntity aci$steelOwner(){return striker.caster();}
    @Override public DragonSlayerKit.Striker aci$striker(){return striker;}
    @Override public ServerLevel aci$logWorld(){return level;}
    @Override public Vec3 aci$logOrigin(){return origin;}
    @Override public Vec3 aci$logDirection(){return forward;}
    @Override public long aci$logStart(){return start;}
}
