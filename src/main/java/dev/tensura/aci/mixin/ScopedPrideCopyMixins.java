package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedPrideCopy;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.SkillHelper;
import net.minecraft.world.phys.Vec3;
import io.github.manasmods.tensura.ability.skill.unique.PrideSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.entity.monster.LesserDaemonEntity;
import io.github.manasmods.tensura.entity.projectile.magic.WindBladeProjectile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedPrideCopyMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        S="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        W="Lio/github/manasmods/tensura/entity/projectile/magic/WindBladeProjectile;",
        ADD="Lnet/minecraft/world/level/Level;addFreshEntity("+E+")Z",
        PRESS="onPressed("+I+L+"II)V",HELD="onHeld("+I+L+"II)Z",RELEASE="onRelease("+I+L+"III)V",
        START="startHoldSkill("+I+"II)Z",END="handleSkillRelease("+I+"IIZ)V",
        READ="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;",
        TEMPLATE="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;",
        MODIFIER="Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;",
        RM=TEMPLATE+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z",
        DOUBLE="hurtDouble("+E+D+"F"+D+"F)Z";

    @Pseudo @Mixin(targets=ScopedPrideCopy.DONOR_TYPE,remap=false)
    abstract class Donor {
        @WrapMethod(method="shootWindCutter("+L+"F)V")
        private void aci$onlyObserveNaturalDaemonBlade(LivingEntity foe,float size,Operation<Void> stock){
            ScopedPrideCopy.donor((LesserDaemonEntity)(Object)this,foe,()->stock.call(foe,size));
        }
        @WrapOperation(method="shootWindCutter("+L+"F)V",require=1,at=@At(value="INVOKE",target=W+"setSkill("+I+")V"))
        private void aci$observeExactRealLearnedDonor(WindBladeProjectile shot,ManasSkillInstance i,Operation<Void> stock){
            ScopedPrideCopy.donorSkill(shot,i,()->stock.call(shot,i));
        }
        @WrapOperation(method="shootWindCutter("+L+"F)V",require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$observeRealIncomingFlight(Level w,Entity shot,Operation<Boolean> stock){
            return ScopedPrideCopy.donorBody(w,shot,()->stock.call(w,shot));
        }
    }
    @Pseudo @Mixin(targets=ScopedPrideCopy.PRIDE_TYPE,remap=false)
    abstract class Pride implements ScopedPrideCopy.PrideWoven {
        @WrapMethod(method="onBeingDamaged("+I+L+D+"F)Z")
        private boolean aci$reactOnlyToNativeOriginal(ManasSkillInstance i,LivingEntity a,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedPrideCopy.observe(i,a,d,amount,()->stock.call(i,a,d,amount));
        }
        @WrapOperation(method="copySkill",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/ability/skill/unique/PrideSkill;learnSubSkill("+I+L+S+"ID)Z"))
        private boolean aci$stockRngAndUnlockReceipt(PrideSkill p,ManasSkillInstance i,LivingEntity a,ManasSkill child,int mode,double chance,Operation<Boolean> stock){
            return ScopedPrideCopy.learned(i,a,child,mode,chance,()->stock.call(p,i,a,child,mode,chance));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=I+"onPressed("+L+"II)V"))
        private void aci$actualNativeChildPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock,ManasSkillInstance parent){
            ScopedPrideCopy.childPress(i,a,key,mode,parent,()->stock.call(i,a,key,mode));
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=I+"onHeld("+L+"II)Z"))
        private boolean aci$actualNativeChildHold(ManasSkillInstance i,LivingEntity a,int n,int mode,Operation<Boolean> stock,ManasSkillInstance parent){
            return ScopedPrideCopy.childHold(i,a,n,mode,parent,()->stock.call(i,a,n,mode));
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=I+"onRelease("+L+"III)V"))
        private void aci$actualNativeChildRelease(ManasSkillInstance i,LivingEntity a,int n,int key,int mode,Operation<Void> stock,ManasSkillInstance parent){
            ScopedPrideCopy.childRelease(i,a,n,key,mode,parent,()->stock.call(i,a,n,key,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedPrideCopy.CHILD_TYPE,remap=false)
    abstract class Wind implements ScopedPrideCopy.WindWoven {
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$childRealPayment(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedPrideCopy.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="shootWindBlade",require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$childNativeProjectile(Level w,Entity p,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedPrideCopy.place(w,p,i,a,()->stock.call(w,p));
        }
    }
    @Mixin(value=Magic.class,remap=false)
    abstract class Attributes {
        @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target=RM))
        private boolean aci$noForeignOriginalAttributeRemoval(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedPrideCopy.emptyTemplate(i,a,mode,stat,id,()->stock.call(stat,id));
        }
        @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target=TEMPLATE+"addOrUpdateTransientModifier("+MODIFIER+")V"))
        private void aci$rememberExactNativeChildAttribute(AttributeInstance stat,AttributeModifier m,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a,int mode){
            ScopedPrideCopy.attr(i,a,mode,stat,m,()->stock.call(stat,m));
        }
        @WrapOperation(method="removeAttributeModifiers",require=1,at=@At(value="INVOKE",target=RM))
        private boolean aci$onlyExactReleasedAttribute(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedPrideCopy.releaseAttr(i,a,mode,stat,id,()->stock.call(stat,id));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract class Store {
        @WrapMethod(method=START)
        private boolean aci$exactParentNativeStart(ManasSkillInstance i,int key,int mode,Operation<Boolean> stock){
            return ScopedPrideCopy.startNative(((SkillStorage)(Object)this).getOwner(),i,key,mode,()->stock.call(i,key,mode));
        }
        @WrapMethod(method=END)
        private void aci$exactParentNativeRelease(ManasSkillInstance i,int key,int mode,boolean skip,Operation<Void> stock){
            ScopedPrideCopy.releaseNative(((SkillStorage)(Object)this).getOwner(),i,key,mode,skip,()->stock.call(i,key,mode,skip));
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",target=READ))
        private Object aci$actualLateParentStart(Changeable<?> v,Operation<Object> stock,ManasSkillInstance i){
            return ScopedPrideCopy.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(v),true);
        }
        @WrapOperation(method=END,require=1,at=@At(value="INVOKE",target=READ,ordinal=0))
        private Object aci$actualLateParentRelease(Changeable<?> v,Operation<Object> stock,ManasSkillInstance i){
            return ScopedPrideCopy.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(v),false);
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+S+"II)V"))
        private void aci$actualNativeParentHeldRecord(LivingEntity a,ManasSkill s,int key,int mode,Operation<Void> stock){
            ScopedPrideCopy.nativeRecord(a,s,key,mode,()->stock.call(a,s,key,mode));
        }
    }
    @Mixin(value=TensuraDamageHelper.class,remap=false)
    abstract class Damage {
        @WrapOperation(method=DOUBLE,require=3,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"))
        private static boolean aci$bothOriginalNativeWindComponents(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedPrideCopy.physical(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method=DOUBLE,require=2,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"invulnerableTime:I"))
        private static void aci$onlyOriginalNativeWindIframe(Entity t,int n,Operation<Void> stock,
                Entity original,DamageSource one,float amount,DamageSource two,float secondary){
            if(ScopedPrideCopy.iframe(t,n,one,two))stock.call(t,n);
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract class Grant {
        @WrapMethod(method="setParentSkill("+S+")V")
        private void aci$captureTrueFreshChild(ManasSkill parent,Operation<Void> stock){
            ScopedPrideCopy.nativeChild((ManasSkillInstance)(Object)this,parent,()->stock.call(parent));
        }
    }
    @Mixin(value=SkillHelper.class,remap=false)
    abstract class Motion {
        private static final String K="knockBack("+E+E+I+"Lnet/minecraft/world/phys/Vec3;DDD)V";
        @WrapOperation(method=K,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/network/api/util/Changeable;of(Ljava/lang/Object;)Lio/github/manasmods/manascore/network/api/util/Changeable;"))
        private static <T> Changeable<T> aci$nativeBeforePrideImpulse(T value,Operation<Changeable<T>> stock,Entity t,Entity a,
              ManasSkillInstance i,Vec3 delta,double force,double negate,double cap){
            return ScopedPrideCopy.impulseValue(t,a,i,force,negate,cap,value,()->stock.call(value));
        }
        @WrapOperation(method=K,require=1,at=@At(value="INVOKE",target=E+"push(Lnet/minecraft/world/phys/Vec3;)V"))
        private static void aci$afterAllNativePrideMovementListeners(Entity t,Vec3 v,Operation<Void> stock){
            if(ScopedPrideCopy.push(t,v))stock.call(t,v);
        }
    }
    @Mixin(value=Entity.class,remap=false)
    abstract class Save {
        @Inject(method="shouldBeSaved",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noCopiedPrivateProjectilePersistence(CallbackInfoReturnable<Boolean> ci){
            if(ScopedPrideCopy.marked((Entity)(Object)this))ci.setReturnValue(false);
        }
    }
}
