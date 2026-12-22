package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSkySupport;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedSkySupport.PKG+"ChantedSkyDragonMagic",remap=false)
public abstract class ScopedSkySupportReleaseMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;stopCharge(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$preserveSkyCharge(LivingEntity a,Operation<Void> stock){
        if(!GrimoireBursts.preserveSkyCharge(a))stock.call(a);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedSkySupport.debit(a,i,mode,()->GrimoireBursts.debit(a,i,mode,()->stock.call(a,i,mode)));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/wind/skydragon/ChantedSkyDragonMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$cast(@Coerce Object owner,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> stock){
        ScopedSkySupport.enter(a,i,mode,()->GrimoireBursts.body(w,i,a,mode,()->stock.call(owner,w,i,a,mode)));
    }
}
