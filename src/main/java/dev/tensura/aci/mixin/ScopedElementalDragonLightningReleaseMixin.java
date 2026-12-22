package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"ChantedLightningDragonMagic",remap=false)
public abstract class ScopedElementalDragonLightningReleaseMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;stopCharge(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$keepForeignCharge(LivingEntity a,Operation<Void> stock){
        if(!GrimoireBursts.preserveDragonCharge(a))stock.call(a);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$elementPay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return GrimoireBursts.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/lightning/lightningdragon/ChantedLightningDragonMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$ownCast(@Coerce Object magic,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> stock){
        GrimoireBursts.body(w,i,a,mode,()->stock.call(magic,w,i,a,mode));
    }
}
