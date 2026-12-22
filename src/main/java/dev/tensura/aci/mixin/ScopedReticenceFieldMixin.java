package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedCommandment;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.commandment.ReticenceDomain$Field",remap=false)
abstract class ScopedReticenceFieldMixin implements ScopedCommandment.NativeSilenceField{
    @Shadow public abstract UUID owner();
    @Shadow public abstract ResourceKey<Level> level();
    @Shadow public abstract Vec3 center();
    @Shadow public abstract double radius();
    @Shadow public abstract long until();
    @Override public UUID aci$owner(){return owner();}
    @Override public ResourceKey<Level> aci$level(){return level();}
    @Override public Vec3 aci$center(){return center();}
    @Override public double aci$radius(){return radius();}
    @Override public long aci$until(){return until();}
}
