package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedVoidRoutes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedVoidRoutes.PREFIX+"VoidMagic",remap=false)
abstract class ScopedNightmareVoidReleaseMixin implements ScopedVoidRoutes.InputHook {
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$nativeStart(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,CallbackInfo cb){
        if(!ScopedVoidRoutes.begin(a,i,age,key,mode))cb.cancel();
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedVoidRoutes.charge(a,i,m,()->stock.call(a,i,m));
    }
}
