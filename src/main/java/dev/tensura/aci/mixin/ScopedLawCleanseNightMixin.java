package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLawCleanse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedLawCleanse.NIGHT_CLASS,remap=false)
abstract class ScopedLawCleanseNightMixin implements ScopedLawCleanse.NightHook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$start(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedLawCleanse.enterNight(a,i,key,mode))cb.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/util/LawControl;cleanseResearched(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$boundedToNativeBase(LivingEntity a,LivingEntity t,Operation<Boolean> original){return ScopedLawCleanse.researched(a)&&original.call(a,t);}
}