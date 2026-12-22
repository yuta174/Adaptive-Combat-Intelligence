package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedRequip;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=ScopedRequip.MISC+"ChantedMiscMagic",remap=false)
abstract class ScopedRequipReleaseMixin {
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/ChantedMiscMagic;intercept(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)Z"))
    private boolean aci$intercept(@Coerce Object owner,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,Operation<Boolean> original){
        return ScopedRequip.intercept(a,i,mode,()->original.call(owner,w,i,a,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> original){
        return ScopedRequip.debit(a,i,m,()->original.call(a,i,m));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/ChantedMiscMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$cast(@Coerce Object caller,ServerLevel w,ManasSkillInstance i,LivingEntity a,int m,Operation<Void> original){
        ScopedRequip.enter(w,a,i,m,()->original.call(caller,w,i,a,m));
    }
}
