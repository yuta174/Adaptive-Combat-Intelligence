package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTime;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedTime.PKG+"ChantedTimeMagic",remap=false)
public abstract class ScopedTimeReleaseMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return dev.tensura.aci.ScopedTempoField.debit(a,i,mode,()->dev.tensura.aci.ScopedTimeAccelerate.debit(a,i,mode,()->dev.tensura.aci.ScopedTimeReactions.debit(a,i,mode,()->ScopedTime.debit(a,i,mode,()->stock.call(a,i,mode)))));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/time/ChantedTimeMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$cast(@Coerce Object owner,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> stock){
        dev.tensura.aci.ScopedTempoField.begin(a,i,mode,()->dev.tensura.aci.ScopedTimeAccelerate.begin(a,i,mode,()->ScopedTime.enter(a,i,mode,()->stock.call(owner,w,i,a,mode))));
    }
}
