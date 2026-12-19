package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresQueuedFields;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.entity.LivingEntity;

@Pseudo
@Mixin(targets=NightmaresQueuedFields.POISON+"$Field",remap=false)
public abstract class NightmaresMiasmaRecordMixin implements NightmaresQueuedFields.FieldAccess {
    @Shadow public abstract LivingEntity caster();
    @Override public LivingEntity aci$caster(){return caster();}
    @Unique private NightmaresQueuedFields.Commit aci$commit;
    @Override public NightmaresQueuedFields.Commit aci$commit(){return aci$commit;}
    @Override public void aci$commit(NightmaresQueuedFields.Commit value){aci$commit=value;}
}
