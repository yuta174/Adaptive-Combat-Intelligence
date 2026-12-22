package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBlackStorms;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=ScopedBlackStorms.PROVIDER,remap=false)
abstract class ScopedBlackStormMixins implements ScopedBlackStorms.Hook {
    @WrapMethod(method="onHeld")
    private boolean aci$ownedHeld(ManasSkillInstance i,LivingEntity a,int t,int mode,Operation<Boolean> stock){
        return ScopedBlackStorms.nativeHeld(a,i,t,mode,()->stock.call(i,a,t,mode));
    }
    @WrapMethod(method="onRelease")
    private void aci$ownedRelease(ManasSkillInstance i,LivingEntity a,int t,int slot,int mode,Operation<Void> stock){
        ScopedBlackStorms.nativeRelease(a,i,t,slot,mode,()->stock.call(i,a,t,slot,mode));
    }
    @WrapOperation(method="onHeld",require=4,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$channelOnlyTag(ManasSkillInstance i,Operation<CompoundTag> stock){
        return ScopedBlackStorms.state(i,()->stock.call(i));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$actualAura(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
        return ScopedBlackStorms.debit(a,aura,mp,()->stock.call(a,aura,mp));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$originalRoster(Level w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
        return ScopedBlackStorms.recipients(w,type,b,p,scoped->stock.call(w,type,b,scoped));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$cosmeticAdd(LivingEntity a,MobEffectInstance visual,Operation<Boolean> stock){
        return ScopedBlackStorms.cueEffect(a,()->stock.call(a,visual));
    }
    @WrapOperation(method="onHeld",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$cosmeticHeldRemoval(LivingEntity a,Holder<MobEffect> visual,Operation<Boolean> stock){
        return ScopedBlackStorms.cueEffect(a,()->stock.call(a,visual));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$cosmeticFinishRemoval(LivingEntity a,Holder<MobEffect> visual,Operation<Boolean> stock){
        return ScopedBlackStorms.cueEffect(a,()->stock.call(a,visual));
    }
    @WrapOperation(method={"onHeld","bolts"},require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/TrueDragonGrief;allowed(Lnet/minecraft/world/level/Level;)Z"))
    private boolean aci$preserveDisabledGrief(Level w,Operation<Boolean> stock){
        return ScopedBlackStorms.grief(w,()->stock.call(w));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/truedragon/storm/BlackStormMagic;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DF)V"))
    private void aci$originalPush(LivingEntity t,Vec3 diff,double distance,float radius,Operation<Void> stock){
        ScopedBlackStorms.push(t,()->stock.call(t,diff,distance,radius));
    }
    @WrapOperation(method="push",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$sweptOriginal(LivingEntity t,Vec3 v,Operation<Void> stock){
        ScopedBlackStorms.movement(t,v,()->stock.call(t,v));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/truedragon/storm/BlackStormMagic;strike(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;ID)V"))
    private void aci$nativeStrike(@Coerce Object spell,ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode,double ep,Operation<Void> stock){
        ScopedBlackStorms.strike(i,a,t,mode,()->stock.call(spell,i,a,t,mode,ep));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/truedragon/storm/BlackStormMagic;execute(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void aci$neverForceKill(LivingEntity t,DamageSource s,Operation<Void> stock){
        ScopedBlackStorms.execute(t,s,()->stock.call(t,s));
    }
    @WrapOperation(method="strike",require=2,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$pinIframes(LivingEntity t,int ticks,Operation<Void> stock){
        ScopedBlackStorms.clearIframes(t,ticks,n->stock.call(t,n));
    }
    @WrapOperation(method="strike",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$pinNativePair(LivingEntity t,DamageSource s,float amount,Operation<Boolean> stock){
        return ScopedBlackStorms.damage(t,s,amount,()->stock.call(t,s,amount));
    }
}
