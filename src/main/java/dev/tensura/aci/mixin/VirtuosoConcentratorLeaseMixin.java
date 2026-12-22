package dev.tensura.aci.mixin;
import dev.tensura.aci.StarlightNativeStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="com.github.lucifel.trvirtuoso.ability.skills.extra.ConcentratorSkill",remap=false)
abstract class VirtuosoConcentratorLeaseMixin {
    @Inject(method="onTick",at=@At("HEAD"),cancellable=true)
    private void aci$guardOwnedRecovery(ManasSkillInstance i,LivingEntity owner,CallbackInfo ci){
        if(!StarlightNativeStances.allowNativeRecoveryTick(i,owner))ci.cancel();
    }
}
