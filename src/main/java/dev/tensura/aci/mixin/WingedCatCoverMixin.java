package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.WingedCatCover;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.space.ShrinkMagic;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ShrinkMagic.class,remap=false)
abstract class WingedCatCoverMixin {
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true)
    private void aci$exactRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,CallbackInfo ci){
        if(!WingedCatCover.claim(a,i,ticks,mode))ci.cancel();
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> n){
        return WingedCatCover.payment(a,i,mode,()->n.call(a,i,mode));
    }
}
