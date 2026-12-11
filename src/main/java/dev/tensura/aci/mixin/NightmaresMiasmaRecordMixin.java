package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresQueuedFields;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets=NightmaresQueuedFields.POISON+"$Field",remap=false)
public abstract class NightmaresMiasmaRecordMixin implements NightmaresQueuedFields.FieldAccess {
    @Unique private NightmaresQueuedFields.Commit aci$commit;
    @Override public NightmaresQueuedFields.Commit aci$commit(){return aci$commit;}
    @Override public void aci$commit(NightmaresQueuedFields.Commit value){aci$commit=value;}
}
