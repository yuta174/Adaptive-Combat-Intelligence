package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.OriginsHeldFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={OriginsHeldFields.BASE_HAKI,OriginsHeldFields.BASE_HERO,OriginsHeldFields.BASE_CHOSEN,OriginsHeldFields.BASE_VILLAIN,OriginsHeldFields.BASE_DEMON},remap=false)
abstract class ScopedCoreHakiSkillMixin implements OriginsHeldFields.ScopedSkill {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(OriginsHeldFields.canPress(a,i,mode))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int duration,int mode,Operation<Boolean> original){
        return OriginsHeldFields.enterHold(a,i,duration,mode)&&original.call(i,a,duration,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int duration,int key,int mode,Operation<Void> original){
        if(!OriginsHeldFields.enterRelease(a,i,mode))return;
        original.call(i,a,duration,key,mode);
        OriginsHeldFields.observeRelease(a,i,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$tickZeroPayment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return OriginsHeldFields.payment(a,i,mode,false,()->original.call(a,i,mode));
    }
}
