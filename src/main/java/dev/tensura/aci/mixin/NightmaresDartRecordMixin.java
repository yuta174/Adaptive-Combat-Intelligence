package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresDarts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets=NightmaresDarts.POISON+"$Dart",remap=false)
public abstract class NightmaresDartRecordMixin implements NightmaresDarts.DartAccess {
    @Shadow @Final private LivingEntity target;
    @Unique private NightmaresDarts.Commit aci$commit;
    @Override public LivingEntity aci$target(){return target;}
    @Override public NightmaresDarts.Commit aci$commit(){return aci$commit;}
    @Override public void aci$commit(NightmaresDarts.Commit commit){aci$commit=commit;}
}
