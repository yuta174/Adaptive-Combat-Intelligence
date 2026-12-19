package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedThunderOrb;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedThunderOrb.TYPE,remap=false)
abstract class ScopedThunderOrbSkillMixin implements ScopedThunderOrb.WovenSkill {
    @WrapMethod(method="onPressed")
    private void aci$ownPrepare(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        ScopedThunderOrb.phase(a,i,0,key,mode,0);stock.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$ownHold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
        ScopedThunderOrb.phase(a,i,tick,-1,mode,1);return stock.call(i,a,tick,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$ownRelease(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
        ScopedThunderOrb.phase(a,i,tick,key,mode,2);stock.call(i,a,tick,key,mode);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$orbBody(Level w,Entity b,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedThunderOrb.sphere(w,b,a,i,key,mode,()->stock.call(w,b));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$oneNativeOrbDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedThunderOrb.debit(a,i,mode,()->stock.call(a,i,mode));
    }
}
