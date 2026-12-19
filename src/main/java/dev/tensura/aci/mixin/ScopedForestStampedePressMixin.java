package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedForestStampede;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedForestStampede.SKILL,remap=false)
public abstract class ScopedForestStampedePressMixin implements ScopedForestStampede.NativeOwner {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedForestStampede.enter(a,i,key,mode))ci.cancel();
    }
}
