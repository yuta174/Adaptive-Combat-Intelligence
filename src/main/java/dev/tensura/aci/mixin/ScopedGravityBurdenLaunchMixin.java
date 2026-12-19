package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCutShots;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets=ScopedCutShots.BURDEN,remap=false)
abstract class ScopedGravityBurdenLaunchMixin {
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true)
    private void aci$nativeAuthorization(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,CallbackInfo ci){
        if(!ScopedCutShots.sphereRelease(a,i,ticks,key,mode))ci.cancel();
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$spawn(Level w,Entity body,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        return ScopedCutShots.insert(w,body,a,()->stock.call(w,body));
    }
}
