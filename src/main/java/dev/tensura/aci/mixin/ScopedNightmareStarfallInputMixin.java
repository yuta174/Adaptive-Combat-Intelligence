package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedStarfallRush;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedStarfallRush.STAR+"ChantedStarMagic",remap=false)
abstract class ScopedNightmareStarfallInputMixin implements ScopedStarfallRush.InputHook {
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int age,int k,int m,CallbackInfo cb){
        if(!ScopedStarfallRush.enter(a,i,age,k,m))cb.cancel();
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedStarfallRush.debit(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/space/star/ChantedStarMagic;chantCircle(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;IF)V"))
    private void aci$visualOnly(@Coerce Object s,ManasSkillInstance i,LivingEntity a,int mode,float radius,Operation<Void> stock){
        if(ScopedStarfallRush.circle(a,i))stock.call(s,i,a,mode,radius);
    }
}
