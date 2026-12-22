package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCutShots;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets=ScopedCutShots.FUSION,remap=false)
abstract class ScopedFusionistInputMixin implements ScopedCutShots.FusionHook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$matterMode(ManasSkillInstance i,LivingEntity a,int key,int m,CallbackInfo ci){
        if(!ScopedCutShots.enterRound(a,i,key,m))ci.cancel();
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$roundCost(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedCutShots.roundPay(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$roundLaunch(Level w,Entity e,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int k,int m){
        return ScopedCutShots.insertRound(w,e,i,a,k,m,()->stock.call(w,e));
    }
}
