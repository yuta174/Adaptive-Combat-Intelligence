package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedLionVessel;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedLionVessel.IMPL,remap=false)
abstract class ScopedLionVesselNativeMixin implements ScopedLionVessel.NativeClassifier {
    @Override @Invoker("isTimeManipulationDamage")
    public abstract boolean aci$isTimeManipulationDamage(DamageSource source);

    @Override @Invoker("hasOverwhelmingEP")
    public abstract boolean aci$hasOverwhelmingEP(LivingEntity defender,DamageSource source);

    @WrapMethod(method="onTakenDamage")
    private boolean aci$originalVesselIncoming(ManasSkillInstance i,LivingEntity defender,DamageSource source,
                                              Changeable<Float> amount,Operation<Boolean> stock){
        return ScopedLionVessel.incoming(i,defender,source,amount,()->stock.call(i,defender,source,amount));
    }

    @WrapOperation(method="onTakenDamage",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/network/api/util/Changeable;set(Ljava/lang/Object;)V"))
    private void aci$onlyOwnedNativeZero(Changeable<?> changed,Object next,Operation<Void> stock,
                                       ManasSkillInstance i,LivingEntity defender,DamageSource source,Changeable<?> amount){
        ScopedLionVessel.nativeZero(i,defender,source,changed,next,v->stock.call(changed,v));
    }

    @WrapOperation(method="castLionVessel",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/nbt/CompoundTag;putLong(Ljava/lang/String;J)V"))
    private void aci$ownOneFreshNativeMarker(CompoundTag tag,String key,long end,Operation<Void> stock,
                                           ManasSkillInstance i,LivingEntity who){
        ScopedLionVessel.nativeMarker(i,who,tag,key,end,()->stock.call(tag,key,end));
    }

    @WrapOperation(method="castLionVessel",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$nativeCooldownOnly(ManasSkillInstance bill,int seconds,int mode,Operation<Void> stock,
                                       ManasSkillInstance i,LivingEntity who){
        ScopedLionVessel.nativeCooldown(bill,who,seconds,mode,()->stock.call(bill,seconds,mode));
    }

    @Inject(method="onTick",at=@At("RETURN"),require=1)
    private void aci$retireOwnedMarkerAfterNativeTick(ManasSkillInstance i,LivingEntity who,CallbackInfo ci){
        ScopedLionVessel.nativeTick(i,who);
    }
}
