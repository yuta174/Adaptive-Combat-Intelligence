package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedWindTornado;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.TornadoBladeMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=TornadoBladeMagic.class,remap=false)
abstract class ScopedWindTornadoSpellMixin implements ScopedWindTornado.SpellHook{
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$nativeLearnedRelease(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,CallbackInfo ci){
        if(!ScopedWindTornado.entry(a,i,held,key,mode))ci.cancel();
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$nativeOnce(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedWindTornado.pay(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="shootWindSphere",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private boolean aci$ownExactCreatedBody(Level w,Entity b,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int mode){
        return ScopedWindTornado.add(w,b,a,i,mode,()->original.call(w,b));
    }
}
