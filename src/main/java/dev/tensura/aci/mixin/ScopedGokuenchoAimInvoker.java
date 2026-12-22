package dev.tensura.aci.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.demon.DemonArts",remap=false)
public interface ScopedGokuenchoAimInvoker{
    @Invoker("lockOn")
    static LivingEntity aci$lockGok(ServerLevel w,LivingEntity caster,double range){throw new AssertionError();}
}
