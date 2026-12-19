package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFlameJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets=ScopedFlameJails.STORM_SKILL,remap=false)
abstract class ScopedFlameJailStormMixin {
    @WrapMethod(method="onRelease")
    private void aci$onlyActualCondensedRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> original){
        if(ScopedFlameJails.stormRelease(a,i,ticks,key,mode))original.call(i,a,ticks,key,mode);
    }
    @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeCondensedDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedFlameJails.stormPay(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$onlyPaidCondensedBody(Level w,Entity e,Operation<Boolean> original){
        return ScopedFlameJails.physicalBody(w,e,true,()->original.call(w,e));
    }
}
