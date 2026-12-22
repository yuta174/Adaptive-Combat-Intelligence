package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedHeroHakiInput;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SkillStorage.class,remap=false)
abstract class ScopedHeroHakiManasStorageMixin implements ScopedHeroHakiInput.BoundStorage {
    @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onPressed(Lnet/minecraft/world/entity/LivingEntity;II)V"))
    private void aci$originalPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        dev.tensura.aci.ScopedThunderOrb.input(a,i,key,mode,false);
        dev.tensura.aci.ScopedChargeLances.nativeInputIdentity(a,i,key,mode,false);
        ScopedHeroHakiInput.calledPress(a,i,key,mode,()->stock.call(i,a,key,mode));
    }
    @WrapOperation(method="handleSkillRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IIZ)V",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onRelease(Lnet/minecraft/world/entity/LivingEntity;III)V"))
    private void aci$originalRelease(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
        dev.tensura.aci.ScopedThunderOrb.input(a,i,key,mode,true);
        dev.tensura.aci.ScopedChargeLances.nativeInputIdentity(a,i,key,mode,true);
        ScopedHeroHakiInput.calledRelease(a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
    }
}
