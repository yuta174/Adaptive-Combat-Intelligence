package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.DragonForceModes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets={
    "com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonToggleMagic",
    "com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonToggleMagic"
},remap=false)
abstract class PairedDragonDriveBillingMixin implements DragonForceModes.DriveWoven {
    @Inject(method="tickEveryTick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$fast(ManasSkillInstance i,LivingEntity a,CallbackInfo n){
        if(DragonForceModes.beforeNative(a,i,true))n.cancel();
    }
    @Inject(method="onTick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$slow(ManasSkillInstance i,LivingEntity a,CallbackInfo n){
        if(DragonForceModes.beforeNative(a,i,false))n.cancel();
    }
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$start(LivingEntity a,double aura,double mp,Operation<Boolean> bill,ManasSkillInstance request){
        return DragonForceModes.driveBill(a,request,aura,mp,false,()->bill.call(a,aura,mp));
    }
    @WrapOperation(method="drain",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$upkeep(LivingEntity a,double aura,double mp,Operation<Boolean> bill,ManasSkillInstance request){
        return DragonForceModes.driveBill(a,request,aura,mp,true,()->bill.call(a,aura,mp));
    }
}
