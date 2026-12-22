package dev.tensura.aci.mixin;

import java.util.List;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.commandment.ReticenceDomain",remap=false)
public interface ScopedReticenceDomainState{
    @Accessor("FIELDS") static List<Object> aci$fields(){throw new AssertionError();}
    @Invoker("silenced") static boolean aci$alreadySilenced(LivingEntity target,ManasSkillInstance i){throw new AssertionError();}
}
