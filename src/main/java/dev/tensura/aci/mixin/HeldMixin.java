package dev.tensura.aci.mixin;
import dev.tensura.aci.Combat;
import io.github.manasmods.manascore.skill.impl.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="io.github.manasmods.manascore.skill.impl.TickingSkill",remap=false)
public abstract class HeldMixin {
    @Shadow(remap=false) private int duration;
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void aci$guard(SkillStorage storage,LivingEntity actor,CallbackInfoReturnable<Boolean> cir){Boolean result=Combat.held((TickingSkill)(Object)this,storage,actor);if(result!=null){if(result)duration++;cir.setReturnValue(result);}}
}
