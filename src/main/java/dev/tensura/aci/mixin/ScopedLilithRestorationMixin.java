package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedLilithRestoration;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedLilithRestoration.TYPE,remap=false)
abstract class ScopedLilithRestorationMixin implements ScopedLilithRestoration.Woven {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$restore(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedLilithRestoration.enter(a,i,key,mode))cb.cancel();
    }
}
