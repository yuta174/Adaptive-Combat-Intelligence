package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedLumin;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Pseudo
@Mixin(targets=ScopedLumin.LUMIN,remap=false)
public interface ScopedLuminState {
    @Accessor("SWORDS") static Map<?,?> aci$swords(){throw new AssertionError();}
    @Accessor("VEILS") static Map<?,?> aci$veils(){throw new AssertionError();}
    @Accessor("LOCKS") static Map<?,?> aci$locks(){throw new AssertionError();}
    @Accessor("RAINS") static List<?> aci$rains(){throw new AssertionError();}
    @Accessor("DAWNS") static List<?> aci$dawns(){throw new AssertionError();}
    @Accessor("NO_FALL") static Map<?,?> aci$noFall(){throw new AssertionError();}
    @Invoker("stepTarget") static Vec3 aci$stepTarget(ServerLevel w,LivingEntity a){throw new AssertionError();}
    @Invoker("aimDirection") static Vec3 aci$direction(LivingEntity a,Vec3 p,double range){throw new AssertionError();}
    @Invoker("aimPoint") static Vec3 aci$aim(ServerLevel w,LivingEntity a,double range){throw new AssertionError();}
}
