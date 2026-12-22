package dev.tensura.aci.mixin;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.GiantificationSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(value=GiantificationSkill.class,remap=false)
public interface ScopedGiantDeactivate {
    @Invoker("deactivate") void aci$nativeEnd(LivingEntity a);
}
