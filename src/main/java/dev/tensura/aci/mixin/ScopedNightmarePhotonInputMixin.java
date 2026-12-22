package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareBodies;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.nbt.CompoundTag;

@Pseudo @Mixin(targets=ScopedNightmareBodies.PHOTON_TYPE,remap=false)
abstract class ScopedNightmarePhotonInputMixin implements ScopedNightmareBodies.Hook {
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int t,int m,Operation<Boolean> stock){
        return ScopedNightmareBodies.heldHook(a,i,t,m,()->stock.call(i,a,t,m));
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int t,int key,int mode,Operation<Void> stock){
        ScopedNightmareBodies.releaseHook(a,i,t,key,mode,()->stock.call(i,a,t,key,mode));
    }

    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$pay(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedNightmareBodies.pay(a,null,0,ap,mp,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
    private void aci$ownFiring(CompoundTag tag,String key,boolean v,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,int t,int m){
        ScopedNightmareBodies.setFiring(tag,key,v,a,i,()->stock.call(tag,key,v));
    }
}
