package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedAnnihilationBloom;
import dev.tensura.aci.ScopedChainReaction;
import dev.tensura.aci.ScopedNuclearFlame;
import dev.tensura.aci.ScopedSwipe;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Observe the original instance dispatch after the shared SkillStorage redirects, never competing for their call instruction. */
@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedManasNativeInputMixin {
    @WrapMethod(method="onPressed(Lnet/minecraft/world/entity/LivingEntity;II)V")
    private void aci$enteredActualStockPress(LivingEntity a,int key,int m,Operation<Void> stock){
        var i=(ManasSkillInstance)(Object)this;
        ScopedNuclearFlame.pressInput(i,a,key,m,()->ScopedChainReaction.pressInput(i,a,key,m,
            ()->ScopedAnnihilationBloom.pressInput(i,a,key,m,()->stock.call(a,key,m))));
    }
    @WrapMethod(method="onRelease(Lnet/minecraft/world/entity/LivingEntity;III)V")
    private void aci$enteredActualStockRelease(LivingEntity a,int n,int key,int m,Operation<Void> stock){
        var i=(ManasSkillInstance)(Object)this;
        if(ScopedSwipe.afterNativeReleaseRedirect(i,a,n,key,m))
            ScopedNuclearFlame.storageRelease(i,a,n,key,m,()->ScopedChainReaction.releaseInput(i,a,n,key,m,false,
                ()->ScopedAnnihilationBloom.releaseInput(i,a,n,key,m,false,()->stock.call(a,n,key,m))));
    }
}
