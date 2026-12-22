package dev.tensura.aci.mixin;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.TitanificationSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(value=TitanificationSkill.class,remap=false)
public interface ScopedTitanDeactivate {
    @Invoker("deactivate") void aci$nativeEnd(ManasSkillInstance i,LivingEntity a);
}
