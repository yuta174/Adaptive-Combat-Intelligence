package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedEarnedPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.vidar.VidarSkill",remap=false)
abstract class ScopedOvercomeOddsMixin implements ScopedEarnedPress.Woven {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$OvercomeOdds(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedEarnedPress.enter(ScopedEarnedPress.VIDAR,a,i,key,mode))cb.cancel();
    }
}
