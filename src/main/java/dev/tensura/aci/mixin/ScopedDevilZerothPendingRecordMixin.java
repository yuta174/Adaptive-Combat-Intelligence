package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import dev.tensura.aci.ScopedDevilZerothDefenses;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts$Pending",remap=false)
abstract class ScopedDevilZerothPendingRecordMixin implements ScopedDevilZerothDefenses.Pending{
    @Shadow @Final private LivingEntity target;
    @Shadow @Final private SlayerArts.Striker striker;
    @Shadow @Final private float amount;
    @Shadow @Final private float burnSeconds;
    public LivingEntity aci$target(){return target;}
    public SlayerArts.Striker aci$key(){return striker;}
    public float aci$raw(){return amount;}
    public float aci$burn(){return burnSeconds;}
}
