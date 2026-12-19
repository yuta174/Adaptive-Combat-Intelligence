package dev.tensura.aci.mixin;

import dev.tensura.aci.SpiritStagSolarBeam;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import io.github.manasmods.tensura.entity.magic.beam.SolarBeamProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=SolarBeamProjectile.class,remap=false)
abstract class StagBeamPersistenceMixin extends BeamProjectile {
    StagBeamPersistenceMixin(EntityType<? extends BeamProjectile> type,Level l){super(type,l);}
    @Override public boolean shouldBeSaved(){return !SpiritStagSolarBeam.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !SpiritStagSolarBeam.marked(this)&&super.saveAsPassenger(tag);}
}
