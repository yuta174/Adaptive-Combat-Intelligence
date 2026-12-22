package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCommandment;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets={ScopedCommandment.FAITH,ScopedCommandment.PURITY,ScopedCommandment.RETICENCE,ScopedCommandment.LOVE},remap=false)
abstract class ScopedCommandmentPressMixin implements ScopedCommandment.NativeShape {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$press(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo cb){
        if(!ScopedCommandment.enter(a,i,k,m))cb.cancel();
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> original){
        return ScopedCommandment.debit(a,i,m,()->original.call(a,i,m));
    }
}