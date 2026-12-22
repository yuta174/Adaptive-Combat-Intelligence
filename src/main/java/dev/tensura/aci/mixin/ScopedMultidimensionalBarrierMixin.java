package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMultidimensionalBarrier;
import dev.tensura.aci.ScopedMultidimensionalConfig;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedMultidimensionalBarrier.TYPE,remap=false)
abstract class ScopedMultidimensionalBarrierMixin implements ScopedMultidimensionalBarrier.Hook {
    @Override public boolean aci$multidimensionalDefaults(){
        return ScopedMultidimensionalConfig.pinned((Object)this);
    }
    @WrapMethod(method="onPressed")
    private void aci$once(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        ScopedMultidimensionalBarrier.providerPress(i,a,key,mode,()->original.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$pressTag(ManasSkillInstance i,Operation<CompoundTag> stock,ManasSkillInstance skill,LivingEntity a,int key,int mode){
        return ScopedMultidimensionalBarrier.pressTag(i,a,()->stock.call(i));
    }
    @WrapOperation(method="onTakenDamage",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$hitTag(ManasSkillInstance i,Operation<CompoundTag> stock,ManasSkillInstance skill,LivingEntity a,DamageSource d,Changeable<Float> v){
        return ScopedMultidimensionalBarrier.hitTag(i,a,d,v,()->stock.call(i));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$payPress(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock,ManasSkillInstance skill,LivingEntity actor,int key,int nativeMode){
        return ScopedMultidimensionalBarrier.press(a,i,key,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onTakenDamage",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfMagiculeConsuming(Lnet/minecraft/world/entity/LivingEntity;D)D"))
    private double aci$payIncoming(LivingEntity a,double cost,Operation<Double> stock,ManasSkillInstance i,LivingEntity actor,DamageSource d,Changeable<Float> v){
        return ScopedMultidimensionalBarrier.damageFee(a,cost,i,d,v,()->stock.call(a,cost));
    }
    @WrapOperation(method="onTakenDamage",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;set(Ljava/lang/Object;)V"))
    private void aci$committedIncoming(Changeable<Float> out,Object next,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,DamageSource d,Changeable<Float> v){
        ScopedMultidimensionalBarrier.setIncoming(i,a,d,out,next,()->stock.call(out,next));
    }
    @WrapOperation(method="applyBarrier",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private static boolean aci$oldPoints(AttributeInstance x,ResourceLocation id,Operation<Boolean> stock,LivingEntity a,ManasSkillInstance i){
        return ScopedMultidimensionalBarrier.removeOn(a,i,x,id,()->stock.call(x,id));
    }
    @WrapOperation(method="applyBarrier",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private static void aci$ownedPoints(AttributeInstance x,AttributeModifier p,Operation<Void> stock,LivingEntity a,ManasSkillInstance i){
        ScopedMultidimensionalBarrier.points(a,i,x,p,()->stock.call(x,p));
    }
    @WrapOperation(method="clearBarrier",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private static boolean aci$clearOwned(AttributeInstance x,ResourceLocation id,Operation<Boolean> stock,LivingEntity a){
        return ScopedMultidimensionalBarrier.removeOff(a,x,id,()->stock.call(x,id));
    }
}
