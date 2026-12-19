package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedOrpheusStrikes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo @Mixin(targets=ScopedOrpheusStrikes.CORE,remap=false)
public interface ScopedOrpheusGeometry {
    @Invoker("enemy") static boolean aci$enemy(LivingEntity a,LivingEntity t){throw new AssertionError();}
    @Invoker("beamEnd") static Vec3 aci$end(LivingEntity a,double reach){throw new AssertionError();}
}
