package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.voidserpent.VoidFxEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedZeroGravity;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public interface ScopedZeroGravityMixins {
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String E="Lnet/minecraft/world/entity/Entity;";
    String V="Lnet/minecraft/world/phys/Vec3;";
    String W="Lnet/minecraft/server/level/ServerLevel;";
    String M="Lnet/minecraft/world/effect/MobEffectInstance;";
    String ADD="Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;I)V";
    String REMOVE="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V";
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.voidmagic.ZeroGravityMagic",remap=false)
    abstract class Cast {
        @WrapMethod(method="lift")
        private static void aci$nativeLift(ServerLevel w,LivingEntity a,Vec3 center,float radius,int ticks,float slam,Operation<Void> stock){
            GrimoireBursts.zeroGravity(w,a,center,radius,ticks,slam,()->stock.call(w,a,center,radius,ticks,slam));
        }
        @WrapOperation(method="lift",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/entity/voidserpent/VoidTargets;around("+W+L+E+V+"D)Ljava/util/List;"))
        private static List<LivingEntity> aci$originalOnly(ServerLevel w,LivingEntity a,Entity exclude,Vec3 p,double r,Operation<List<LivingEntity>> stock){
            return ScopedZeroGravity.roster(w,a,exclude,p,r,()->stock.call(w,a,exclude,p,r));
        }
        @WrapOperation(method="lift",require=1,at=@At(value="INVOKE",target=L+"addEffect("+M+E+")Z"))
        private static boolean aci$weightless(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
            return ScopedZeroGravity.status(t,e,a,()->stock.call(t,e,a));
        }
        @WrapOperation(method="lift",require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement("+V+")V"))
        private static void aci$initialNativeImpulse(LivingEntity t,Vec3 v,Operation<Void> stock){
            ScopedZeroGravity.impulse(t,v,()->stock.call(t,v));
        }
        @WrapOperation(method="lift",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hurtMarked:Z"))
        private static void aci$nativeMotionMark(LivingEntity t,boolean enabled,Operation<Void> stock){
            if(ScopedZeroGravity.marked(t))stock.call(t,enabled);
        }
        @WrapOperation(method="lift",require=2,at=@At(value="INVOKE",
            target="Lnet/minecraft/nbt/CompoundTag;remove(Ljava/lang/String;)V"))
        private static void aci$noForeignSlamTagRemoval(CompoundTag tag,String key,Operation<Void> stock){
            if(ScopedZeroGravity.tag(tag,key))stock.call(tag,key);
        }
        @WrapOperation(method="lift",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/entity/voidserpent/VoidFxEntity;spawn("+W+"I"+V+V+"FI)Lcom/github/hvnbael/trnightmare/entity/voidserpent/VoidFxEntity;"))
        private static VoidFxEntity aci$nativeShortUnsavedVisual(ServerLevel w,int k,Vec3 a,Vec3 b,float r,int ticks,Operation<VoidFxEntity> stock){
            return ScopedZeroGravity.visualization(w,k,a,b,r,ticks)?stock.call(w,k,a,b,r,ticks):null;
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.effect.WeightlessEffect",remap=false)
    abstract class Weight {
        @WrapMethod(method="applyEffectTick")
        private boolean aci$livingNativeWeightless(LivingEntity t,int amp,Operation<Boolean> stock){
            return ScopedZeroGravity.statusTick(t,amp,()->stock.call(t,amp));
        }
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"))
        private void aci$recheckPhysicalWrites(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedZeroGravity.tickMotion(t,x,y,z,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"fallDistance:F"))
        private void aci$fallOnlyWithMotion(LivingEntity t,float f,Operation<Void> stock){
            if(ScopedZeroGravity.motionCommitted(t))stock.call(t,f);
        }
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"hurtMarked:Z"))
        private void aci$cuesOnlyWithMotion(LivingEntity t,boolean b,Operation<Void> stock){
            if(ScopedZeroGravity.motionCommitted(t))stock.call(t,b);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.VoidMagicEvents",remap=false)
    abstract class Expiry {
        @Inject(method="onExpired",at=@At("HEAD"),cancellable=true,require=1)
        private static void aci$noForeignStoredSlam(MobEffectEvent.Expired e,CallbackInfo ci){
            if(!ScopedZeroGravity.naturalExpiry(e.getEntity(),e.getEffectInstance()))ci.cancel();
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    abstract class NativeEffects {
        @WrapOperation(method="onEffectAdded",require=1,at=@At(value="INVOKE",target=ADD))
        private void aci$scopeAttributeLifetime(MobEffect eff,AttributeMap map,int amp,Operation<Void> stock,MobEffectInstance e){
            ScopedZeroGravity.stockAttrs((LivingEntity)(Object)this,e,()->stock.call(eff,map,amp));
        }
        @WrapOperation(method={"onEffectRemoved","onEffectUpdated"},require=2,at=@At(value="INVOKE",target=REMOVE))
        private void aci$removeOnlyOwnedAttribute(MobEffect eff,AttributeMap map,Operation<Void> stock,MobEffectInstance e){
            ScopedZeroGravity.removeAttrs((LivingEntity)(Object)this,e,()->stock.call(eff,map));
        }
    }
    @Mixin(value=MobEffect.class,remap=false)
    abstract class NativeAttr {
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$cannotReplaceForeign(AttributeInstance a,ResourceLocation key,Operation<Boolean> stock){
            return ScopedZeroGravity.removeAttr(a,key,()->stock.call(a,key));
        }
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$ephemeralNativeModifier(AttributeInstance a,AttributeModifier m,Operation<Void> stock){
            ScopedZeroGravity.addAttr(a,m,()->stock.call(a,m));
        }
    }
}
