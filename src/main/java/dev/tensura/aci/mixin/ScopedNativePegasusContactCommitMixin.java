package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Stack;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedNativePegasusContactCommitMixin {
    @Unique private static final String HURT="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z";
    @Unique private static final String APPLY="actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V";
    @Unique private static final String KNOCK="knockback(DDD)V";
    @Shadow protected Stack<DamageContainer> damageContainers;

    @WrapMethod(method=HURT)
    private boolean aci$ownOnlyNativeImpactFrame(DamageSource source,float amount,Operation<Boolean> stock){
        var f=aci$exactImpact((LivingEntity)(Object)this,source);
        if(f==null)return dev.tensura.aci.ScopedChainExplosion.unarmedDamage((LivingEntity)(Object)this,source)&&stock.call(source,amount);
        if(f.entered||!f.live())return false;
        f.entered=true;
        try{return stock.call(source,amount);}
        catch(ScopedNativePegasusContactFrame.Declined declined){
            if(declined!=f.declined)throw declined;
            return false;
        }finally{
            // The pinned early event veto does not pop. Ordinary native completion does; never pop a foreign or enclosing frame.
            if(f.container!=null&&!damageContainers.isEmpty()&&damageContainers.peek()==f.container)damageContainers.pop();
        }
    }

    @WrapOperation(method=HURT,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/common/CommonHooks;onEntityIncomingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)Z"),require=1)
    private boolean aci$afterNativeIncoming(LivingEntity target,DamageContainer container,Operation<Boolean> stock){
        var f=aci$exactImpact(target,container.getSource());
        if(f==null){
            return dev.tensura.aci.ScopedBoundlessNeverZero.incoming(target,container,()->
                dev.tensura.aci.ScopedSteelAxoHaki.incoming(target,container,()->
                dev.tensura.aci.ScopedAssaultMode.incoming(target,container,()->{
                    boolean canceled=stock.call(target,container);
                    dev.tensura.aci.ScopedPatienceFortitude.incomingComplete(target,container,canceled);
                    return canceled;
                })));
        }
        if(f.container!=null)throw f.declined;
        f.container=container;
        if(!f.live())return true;
        return stock.call(target,container)||!f.live();
    }

    @WrapOperation(method=APPLY,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/common/CommonHooks;onLivingDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)F"),require=1)
    private float aci$afterNativeDamagePre(LivingEntity target,DamageContainer container,Operation<Float> stock){
        var f=aci$exactImpact(target,container.getSource());
        if(f==null)return stock.call(target,container);
        if(f.container!=container)throw f.declined;
        if(!dev.tensura.aci.ScopedAscensionPrickly.mayCommit(target,container.getSource())||!dev.tensura.aci.ScopedHatefulShiver.commit(target,container.getSource())
            ||!dev.tensura.aci.ScopedTuskNails.mayCommit(target,container.getSource()))throw f.declined;
        f.still();
        float value=stock.call(target,container);
        f.resultingAmount(value); // original and nonlethal policy before absorption/CombatTracker/health; no stock amount rewrite
        return value;
    }

    @WrapOperation(method=APPLY,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V"),require=1)
    private void aci$beforeNativeAbsorption(LivingEntity target,float value,Operation<Void> stock,DamageSource source,float amount){
        aci$stillExact(target,source);
        stock.call(target,value);
    }

    @WrapOperation(method=APPLY,at=@At(value="INVOKE",target="Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"),require=1)
    private void aci$beforeNativeCombatRecord(CombatTracker tracker,DamageSource source,float value,Operation<Void> stock){
        aci$stillExact((LivingEntity)(Object)this,source);
        stock.call(tracker,source,value);
    }

    @WrapOperation(method=APPLY,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),require=1)
    private void aci$beforeNativeHealth(LivingEntity target,float value,Operation<Void> stock,DamageSource source,float amount){
        var f=aci$exactImpact(target,source);
        if(f!=null)f.healthWrite(value);
        stock.call(target,value);
    }

    @WrapOperation(method=HURT,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"),require=1)
    private void aci$nativeHurtImpulse(LivingEntity target,double power,double x,double z,Operation<Void> stock,DamageSource source,float amount){
        var f=aci$exactImpact(target,source);
        if(f==null){stock.call(target,power,x,z);return;}
        if(f.external())ScopedNativePegasusContactFrame.knockExternal(f,()->stock.call(target,power,x,z));
        else ScopedNativePegasusContactFrame.knock(f.body,target,()->stock.call(target,power,x,z));
    }

    @WrapMethod(method=KNOCK)
    private void aci$ownOnlyNativeImpulseFrame(double power,double x,double z,Operation<Void> stock){
        var f=ScopedNativePegasusContactFrame.IMPULSE.get();
        if(f==null||f.target!=(Object)this){stock.call(power,x,z);return;}
        // A recursively issued knockback from a foreign listener is not this captured native impulse.
        if(f.entered){
            ScopedNativePegasusContactFrame.IMPULSE.remove();
            try{stock.call(power,x,z);}finally{ScopedNativePegasusContactFrame.IMPULSE.set(f);}
            return;
        }
        if(!f.live())return;
        f.entered=true;
        stock.call(power,x,z);
    }

    @WrapOperation(method=KNOCK,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/common/CommonHooks;onLivingKnockBack(Lnet/minecraft/world/entity/LivingEntity;FDD)Lnet/neoforged/neoforge/event/entity/living/LivingKnockBackEvent;"),require=1)
    private LivingKnockBackEvent aci$afterNativeKnockEvent(LivingEntity target,float power,double x,double z,Operation<LivingKnockBackEvent> stock){
        var observed=stock.call(target,power,x,z);
        var f=ScopedNativePegasusContactFrame.IMPULSE.get();
        if(f!=null&&f.target==target&&(!f.live()||f.cause!=null&&
            (!Float.isFinite(observed.getStrength())||observed.getStrength()>2F
            ||!Double.isFinite(observed.getRatioX())||!Double.isFinite(observed.getRatioZ()))))observed.setCanceled(true);
        return observed;
    }

    @WrapOperation(method=KNOCK,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"),require=1)
    private void aci$beforeNativeImpulseWrite(LivingEntity target,double x,double y,double z,Operation<Void> stock){
        var f=ScopedNativePegasusContactFrame.IMPULSE.get();
        if(f==null||f.target!=target||f.live()&&(f.cause==null||
            Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&x*x+y*y+z*z<=9D))stock.call(target,x,y,z);
    }

    @Unique private static ScopedNativePegasusContactFrame.Impact aci$exactImpact(LivingEntity target,DamageSource source){
        var f=ScopedNativePegasusContactFrame.IMPACT.get();
        return f!=null&&f.exact(target,source)?f:null;
    }

    @Unique private static void aci$stillExact(LivingEntity target,DamageSource source){
        var f=aci$exactImpact(target,source);
        if(f!=null)f.still();
    }
}
