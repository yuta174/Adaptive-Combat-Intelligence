package dev.tensura.aci.mixin;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire",remap=false)
public interface GrimoirePressureState {
    @Accessor("ZONES") static List<?> aci$zones(){throw new AssertionError();}
    @Invoker("addSoul") static void aci$credit(LivingEntity owner,LivingEntity dead,ServerLevel world){throw new AssertionError();}
}
