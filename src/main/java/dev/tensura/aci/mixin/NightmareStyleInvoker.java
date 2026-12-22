package dev.tensura.aci.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.battlewill.FightingStylesSkill",remap=false)
public interface NightmareStyleInvoker{
    @Invoker("deactivate") void aci$endStyle(ManasSkillInstance i,LivingEntity a,boolean announcement);
}
