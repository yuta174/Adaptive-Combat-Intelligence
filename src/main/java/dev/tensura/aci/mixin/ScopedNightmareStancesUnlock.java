package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedNightmareStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
@Pseudo @Mixin(targets=ScopedNightmareStances.BATTLE,remap=false)
public interface ScopedNightmareStancesUnlock {
    @Invoker("unlock")
    static void aci$unlock(ManasSkillInstance i,LivingEntity a,int mode,boolean cooldown){throw new AssertionError();}
}
