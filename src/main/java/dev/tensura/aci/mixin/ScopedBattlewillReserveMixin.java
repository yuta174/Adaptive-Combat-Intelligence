package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBattlewillHolds;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets=ScopedBattlewillHolds.PKG+"BattlewillArt",remap=false)
public abstract class ScopedBattlewillReserveMixin {
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true)
    private void aci$holdIdentity(ManasSkillInstance i,LivingEntity a,int d,int mode,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedBattlewillHolds.heldIdentity(a,i,d,mode))ci.setReturnValue(false);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
    private void aci$once(IExistence store,double remainder,Operation<Void> stock){
        ScopedBattlewillHolds.convertDebit(store,remainder,()->stock.call(store,remainder));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;gainAura(Lnet/minecraft/world/entity/LivingEntity;DLio/github/manasmods/tensura/util/EnergyHelper$GainType;)V"))
    private void aci$nativeGain(LivingEntity a,double gain,EnergyHelper.GainType type,Operation<Void> stock){
        ScopedBattlewillHolds.convertGain(a,gain,type,()->stock.call(a,gain,type));
    }
}
