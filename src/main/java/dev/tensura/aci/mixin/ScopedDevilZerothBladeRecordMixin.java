package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import dev.tensura.aci.ScopedDevilZerothDefenses;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts$Blade",remap=false)
abstract class ScopedDevilZerothBladeRecordMixin implements ScopedDevilZerothDefenses.Blade{
    @Shadow @Final private LivingEntity owner;
    @Shadow @Final private SlayerArts.Striker striker;
    @Shadow @Final private long until;
    public LivingEntity aci$actor(){return owner;}
    public SlayerArts.Striker aci$key(){return striker;}
    public long aci$until(){return until;}
}
