package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedChantedSteel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedChantedSteel.FIELD,remap=false)
public abstract class ScopedSteelFieldExtension implements ScopedChantedSteel.FieldData {
    @Unique private ScopedChantedSteel.Lease aci$extLease;
    public ScopedChantedSteel.Lease aci$steelLease(){return aci$extLease;}
    public void aci$steelLease(ScopedChantedSteel.Lease x){aci$extLease=x;}
    @Accessor("caster") public abstract LivingEntity aci$steelOwner();
    @Accessor("level") public abstract ServerLevel aci$world();
    @Accessor("source") public abstract DamageSource aci$damageSource();
    @Accessor("center") public abstract Vec3 aci$center();
    @Accessor("until") public abstract long aci$until();
}
