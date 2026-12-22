package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChargeLances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedChargeLances.ICE,ScopedChargeLances.ICICLES},remap=false)
abstract class ScopedChargeLancesSkillMixin implements ScopedChargeLances.SkillHook {
    @WrapMethod(method="onPressed")
    private void aci$originalPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        if(ScopedChargeLances.nativePhase(a,i,0,key,mode,0))stock.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$originalHeld(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
        return ScopedChargeLances.nativePhase(a,i,tick,-1,mode,1)&&stock.call(i,a,tick,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$originalRelease(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
        if(ScopedChargeLances.nativePhase(a,i,tick,key,mode,2))stock.call(i,a,tick,key,mode);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$markExactPreparedLance(Level w,Entity e,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedChargeLances.add(w,e,a,i,key,mode,()->stock.call(w,e));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$oneNativeGroupDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedChargeLances.debit(a,i,mode,()->stock.call(a,i,mode));
    }
}
