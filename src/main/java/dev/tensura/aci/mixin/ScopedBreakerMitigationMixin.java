package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBreakerMitigation;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedBreakerMitigation.BREAKER,ScopedBreakerMitigation.ABADDON},remap=false)
abstract class ScopedBreakerMitigationMixin {
    @WrapMethod(method="onTakenDamage")
    private boolean aci$oneOriginalSpatialHit(ManasSkillInstance i,LivingEntity a,DamageSource source,Changeable<Float> amount,Operation<Boolean> stock){
        return ScopedBreakerMitigation.incoming(i,a,source,amount,()->stock.call(i,a,source,amount));
    }
    @WrapOperation(method="onTakenDamage",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/network/api/util/Changeable;set(Ljava/lang/Object;)V"))
    private void aci$originalNativeMitigation(Changeable<?> changed,Object next,Operation<Void> stock,
        ManasSkillInstance i,LivingEntity a,DamageSource source,Changeable<?> amount){
        if(ScopedBreakerMitigation.ownOnlyNativeScalar(i,a,source,changed,next))stock.call(changed,next);
    }
    @WrapOperation(method={"onToggleOn","onToggleOff"},require=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
    private void aci$ownedNativeToggleWrite(CompoundTag tag,String key,boolean value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedBreakerMitigation.ownedMarker(i,a,tag,key,value,()->stock.call(tag,key,value));
    }
}
