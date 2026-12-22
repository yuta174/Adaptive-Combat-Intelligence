package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedPrismaticFracture;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedPrismaticFracture.IMPL,remap=false)
abstract class ScopedTrAddonPrismaticFractureMixin implements ScopedPrismaticFracture.Woven {
    @WrapMethod(method="onTakenDamage")
    private boolean aci$observeNativeBank(ManasSkillInstance i,LivingEntity a,DamageSource d,Changeable<Float> amount,Operation<Boolean> stock){
        return ScopedPrismaticFracture.incoming(a,i,d,amount.get(),()->stock.call(i,a,d,amount));
    }
    @WrapMethod(method="onPressed")
    private void aci$exactNativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        ScopedPrismaticFracture.enter(a,i,key,mode,()->stock.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$singleNativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedPrismaticFracture.pay(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeVolley(Level w,Entity e,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedPrismaticFracture.insert(w,e,a,i,key,mode,()->stock.call(w,e));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",ordinal=1,target="Lnet/minecraft/nbt/CompoundTag;putFloat(Ljava/lang/String;F)V"))
    private void aci$exactNativeSpend(CompoundTag tag,String field,float value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,int key,int mode){
        ScopedPrismaticFracture.spend(tag,field,value,a,i,key,mode,()->stock.call(tag,field,value));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$exactNativeCooldown(ManasSkillInstance i,int value,int mode,Operation<Void> stock,
            ManasSkillInstance input,LivingEntity a,int key,int inputMode){
        ScopedPrismaticFracture.cooldown(i,value,mode,a,()->stock.call(i,value,mode));
    }
}
