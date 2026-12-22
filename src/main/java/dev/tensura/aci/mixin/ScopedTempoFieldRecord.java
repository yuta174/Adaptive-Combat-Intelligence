package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedTempoField;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedTempoField.FIELD,remap=false)
interface ScopedTempoFieldRecord extends ScopedTempoField.NativeField {
    @Override @Accessor("level") ServerLevel aci$tempoLevel();
    @Override @Accessor("caster") LivingEntity aci$tempoCaster();
    @Override @Accessor("center") Vec3 aci$tempoCenter();
    @Override @Accessor("radius") double aci$tempoRadius();
    @Override @Accessor("left") int aci$tempoLeft();
    @Override @Accessor("left") void aci$tempoLeft(int value);
}
