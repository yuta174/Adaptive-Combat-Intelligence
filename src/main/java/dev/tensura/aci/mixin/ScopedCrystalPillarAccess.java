package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedCrystalPillar;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo @Mixin(targets=ScopedCrystalPillar.NATIVE,remap=false)
public interface ScopedCrystalPillarAccess {
    @Accessor("WALLS") static List<?> walls(){throw new AssertionError();}
    @Invoker("facing") static Vec3 facing(LivingEntity a){throw new AssertionError();}
    @Invoker("ground") static Vec3 ground(ServerLevel w,Vec3 v,double up,double down){throw new AssertionError();}
}
