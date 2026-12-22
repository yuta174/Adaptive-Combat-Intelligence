package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedPatienceFortitude;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedPatienceFortitudeMixins {
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String H="holdFortitude("+L+"I)V";
    String E="endFortitude("+L+")V";
    String R="root("+L+"Z)V";
    String ON="onHeld("+I+L+"II)Z";
    String OFF="onRelease("+I+L+"III)V";
    String PRESS="startHoldSkill("+I+"II)Z";
    String RELEASE="handleSkillRelease("+I+"IIZ)V";
    String READ="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;";
    String ATTR="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    String MOD="Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;";
    String INCOMING="Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;";

    @Pseudo @Mixin(targets=ScopedPatienceFortitude.HELPER,remap=false)
    interface Access {
        @Accessor("FORTITUDE") static Map<UUID,Long> aci$fortitude(){throw new AssertionError();}
        @Accessor("DOMAINS") static Set<UUID> aci$domains(){throw new AssertionError();}
    }

    @Pseudo @Mixin(targets=ScopedPatienceFortitude.TYPE,remap=false)
    abstract class Input implements ScopedPatienceFortitude.Woven {
        @Inject(method=ON,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$ownPatienceHold(ManasSkillInstance i,LivingEntity a,int n,int m,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedPatienceFortitude.nativeHeld(a,i,n,m))ci.setReturnValue(false);
        }
        @Inject(method=OFF,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$ownPatienceRelease(ManasSkillInstance i,LivingEntity a,int n,int key,int m,CallbackInfo ci){
            if(!ScopedPatienceFortitude.nativeRelease(a,i,n,key,m))ci.cancel();
        }
        @WrapOperation(method=ON,require=1,at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+")V"))
        private void aci$normalPatienceMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedPatienceFortitude.mastery(a,i,()->stock.call(i,a));
        }
    }

    @Pseudo @Mixin(targets=ScopedPatienceFortitude.HELPER,remap=false)
    abstract class Helper {
        @WrapMethod(method=H)
        private static void aci$ownFortitudeHelper(LivingEntity a,int n,Operation<Void> stock){
            ScopedPatienceFortitude.enterHelper(a,n,()->stock.call(a,n));
        }
        @WrapMethod(method=E)
        private static void aci$ownFortitudeEnd(LivingEntity a,Operation<Void> stock){
            ScopedPatienceFortitude.endHelper(a,()->stock.call(a));
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$stockFortitudeExpiry(Map<?,?> map,Object k,Object v,Operation<Object> stock,LivingEntity a){
            return ScopedPatienceFortitude.put(a,map,k,v,()->stock.call(map,k,v));
        }
        @WrapOperation(method=E,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$releaseOwnedFortitudeExpiry(Map<?,?> map,Object k,Operation<Object> stock,LivingEntity a){
            return ScopedPatienceFortitude.remove(a,map,k,()->stock.call(map,k));
        }
        @WrapOperation(method=R,require=2,at=@At(value="INVOKE",target=ATTR+"addTransientModifier("+MOD+")V"))
        private static void aci$ownedNativeRoots(AttributeInstance attr,AttributeModifier m,Operation<Void> stock,LivingEntity a){
            ScopedPatienceFortitude.addRoot(a,attr,m,()->stock.call(attr,m));
        }
        @WrapOperation(method=R,require=2,at=@At(value="INVOKE",target=ATTR+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private static boolean aci$releaseOnlyOwnedRoots(AttributeInstance attr,ResourceLocation id,Operation<Boolean> stock,LivingEntity a){
            return ScopedPatienceFortitude.removeRoot(a,attr,id,()->stock.call(attr,id));
        }
        @WrapOperation(method="onServerTick",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/skill/unique/PatienceHelper;"+R))
        private static void aci$unloadedFortitudeExpiry(LivingEntity a,boolean on,Operation<Void> stock,
                                                        @Local(index=3) Map.Entry<?,?> expired){
            ScopedPatienceFortitude.expiryRoot(a,on,expired,()->stock.call(a,on));
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"))
        private static void aci$nativeFortitudeClamp(LivingEntity a,double x,double y,double z,Operation<Void> stock){
            ScopedPatienceFortitude.motion(a,x,y,z,()->stock.call(a,x,y,z));
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setAura(D)V"))
        private static void aci$pairedFortitudeNativeAura(IExistence ep,double value,Operation<Void> stock,LivingEntity a){
            ScopedPatienceFortitude.aura(a,ep,value,()->stock.call(ep,value));
        }
        @WrapOperation(method="onIncomingDamage("+INCOMING+")V",require=1,at=@At(value="INVOKE",target=INCOMING+"setAmount(F)V"))
        private static void aci$nativeFortitudeOnlyAgainstOriginal(LivingIncomingDamageEvent e,float after,Operation<Void> stock){
            ScopedPatienceFortitude.reduce(e,after,v->stock.call(e,(float)v));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Store {
        @WrapMethod(method=PRESS)
        private boolean aci$startFortitude(ManasSkillInstance i,int key,int m,Operation<Boolean> stock){
            return ScopedPatienceFortitude.dispatch(((SkillStorage)(Object)this).getOwner(),i,key,m,()->stock.call(i,key,m));
        }
        @WrapMethod(method=RELEASE)
        private void aci$releaseFortitude(ManasSkillInstance i,int key,int m,boolean interrupted,Operation<Void> stock){
            ScopedPatienceFortitude.dispatchRelease(((SkillStorage)(Object)this).getOwner(),i,key,m,interrupted,()->stock.call(i,key,m,interrupted));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=READ))
        private Object aci$activationVetoAndOriginalSkill(Changeable<?> c,Operation<Object> stock,ManasSkillInstance i){
            return ScopedPatienceFortitude.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(c),true);
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+"Lio/github/manasmods/manascore/skill/api/ManasSkill;II)V"))
        private void aci$ownExactFortitudeHeldRecord(LivingEntity a,ManasSkill s,int mode,int key,Operation<Void> stock){
            ScopedPatienceFortitude.createHeld(a,s,key,mode,()->stock.call(a,s,mode,key));
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=READ,ordinal=0))
        private Object aci$releaseVetoAndOriginalSkill(Changeable<?> c,Operation<Object> stock,ManasSkillInstance i){
            return ScopedPatienceFortitude.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(c),false);
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=READ,ordinal=1))
        private Object aci$actualReleaseDuration(Changeable<?> c,Operation<Object> stock){
            return ScopedPatienceFortitude.releaseDuration(((SkillStorage)(Object)this).getOwner(),stock.call(c));
        }
    }
}
