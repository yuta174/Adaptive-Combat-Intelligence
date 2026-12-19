package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedThunderCoat;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedThunderCoat.TYPE,remap=false)
abstract class ScopedThunderCoatMixin implements ScopedThunderCoat.Woven {
    @Unique private static final String ACI_HIT="onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lio/github/manasmods/manascore/network/api/util/Changeable;)Z";
    @WrapMethod(method="onRelease")
    private void aci$oneCoatOnly(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        ScopedThunderCoat.enter(a,i,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$privateActivationCount(ManasSkillInstance value,Operation<CompoundTag> stock,
            ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        return ScopedThunderCoat.releaseTag(value,a,key,mode,()->stock.call(value));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",ordinal=0,
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$oneNativeCoatDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedThunderCoat.bill(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapMethod(method=ACI_HIT)
    private boolean aci$originalPhysicalProc(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> amount,Operation<Boolean> stock){
        return ScopedThunderCoat.damage(i,a,t,d,()->stock.call(i,a,t,d,amount));
    }
    @WrapOperation(method=ACI_HIT,require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$exactOriginalCounter(ManasSkillInstance value,Operation<CompoundTag> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> amount){
        return ScopedThunderCoat.hitTag(value,a,t,d,()->stock.call(value));
    }
    @WrapOperation(method=ACI_HIT,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/nbt/CompoundTag;putInt(Ljava/lang/String;I)V"))
    private void aci$oneAuthenticDecrement(CompoundTag tag,String k,int value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> amount){
        if(ScopedThunderCoat.counterWrite(tag,k,value,i,a,t,d))stock.call(tag,k,value);
    }
    @WrapOperation(method=ACI_HIT,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,ordinal=0,
        target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$originalPreDamageFrames(LivingEntity t,int value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource d,Changeable<Float> amount){
        if(ScopedThunderCoat.frameWrite(t,a,i,d,false))stock.call(t,value);
    }
    @WrapOperation(method=ACI_HIT,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,ordinal=1,
        target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$originalPostDamageFrames(LivingEntity t,int value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource d,Changeable<Float> amount){
        if(ScopedThunderCoat.frameWrite(t,a,i,d,true))stock.call(t,value);
    }
    @WrapOperation(method=ACI_HIT,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/LivingEntity;hurtTime:I"))
    private void aci$originalPostHurtTime(LivingEntity t,int value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource d,Changeable<Float> amount){
        if(ScopedThunderCoat.frameWrite(t,a,i,d,true))stock.call(t,value);
    }
    @WrapOperation(method=ACI_HIT,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$oneNativeCoatDamage(LivingEntity t,DamageSource own,float raw,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource incoming,Changeable<Float> amount){
        return ScopedThunderCoat.proc(t,a,i,incoming,own,raw,()->stock.call(t,own,raw));
    }
}
