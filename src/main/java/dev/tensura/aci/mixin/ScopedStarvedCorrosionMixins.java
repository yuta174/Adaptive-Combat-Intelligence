package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedStarvedCorrosion;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;
import java.util.function.Predicate;

public interface ScopedStarvedCorrosionMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String D="Lnet/minecraft/world/damagesource/DamageSource;";
    String HELD="onHeld("+I+L+"II)Z";
    String CORROSION="corrosion("+I+L+"II)Z";
    String READ="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;";
    String PRESS="startHoldSkill("+I+"II)Z";
    String RELEASE="handleSkillRelease("+I+"IIZ)V";
    String ATTR="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    String MODIFIER="Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;";
    String RM=ATTR+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z";

    @Pseudo @Mixin(targets=ScopedStarvedCorrosion.TYPE,remap=false)
    abstract class Input implements ScopedStarvedCorrosion.Woven{
        @Inject(method="onPressed("+I+L+"II)V",at=@At("HEAD"),require=1)
        private void aci$starvedPress(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
            ScopedStarvedCorrosion.pressed(a,i,key,mode);
        }
        @Inject(method=HELD,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$starvedNativeCadence(ManasSkillInstance i,LivingEntity a,int n,int mode,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedStarvedCorrosion.held(a,i,n,mode))ci.setReturnValue(false);
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$starvedNativeZeroCheck(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedStarvedCorrosion.energyCheck(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$onlyOriginalInStockCorrosionRoster(Level w,Class<T> cls,AABB box,Predicate<? super T> filter,
                                                                           Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedStarvedCorrosion.roster(i,a,w,cls,box,()->stock.call(w,cls,box,filter));
        }
        @WrapOperation(method=HELD,require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private boolean aci$corrodeOriginalNonLethally(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock,
                                                      ManasSkillInstance i,LivingEntity a){
            return ScopedStarvedCorrosion.damage(i,a,t,d,raw,()->stock.call(t,d,raw));
        }
    }

    @Pseudo @Mixin(targets=ScopedStarvedCorrosion.GOURMET_TYPE,remap=false)
    abstract class GourmetInput implements ScopedStarvedCorrosion.Woven{
        @Inject(method="onPressed("+I+L+"II)V",at=@At("HEAD"),require=1)
        private void aci$gourmetPress(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
            ScopedStarvedCorrosion.pressed(a,i,key,mode);
        }
        @Inject(method=HELD,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$gourmetNativeCadence(ManasSkillInstance i,LivingEntity a,int n,int mode,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedStarvedCorrosion.held(a,i,n,mode))ci.setReturnValue(false);
        }
        @WrapOperation(method=CORROSION,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$gourmetNativePaidCheck(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedStarvedCorrosion.energyCheck(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=CORROSION,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$onlyOriginalInStockGourmetRoster(Level w,Class<T> cls,AABB box,Predicate<? super T> filter,
                                                                           Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedStarvedCorrosion.roster(i,a,w,cls,box,()->stock.call(w,cls,box,filter));
        }
        @WrapOperation(method=CORROSION,require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private boolean aci$gourmetCorrodeOriginalNonLethally(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock,
                                                      ManasSkillInstance i,LivingEntity a){
            return ScopedStarvedCorrosion.damage(i,a,t,d,raw,()->stock.call(t,d,raw));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Store{
        @WrapMethod(method=PRESS)
        private boolean aci$starvedHoldStart(ManasSkillInstance i,int key,int m,Operation<Boolean> stock){
            return ScopedStarvedCorrosion.dispatchPress(((SkillStorage)(Object)this).getOwner(),i,key,m,()->stock.call(i,key,m));
        }
        @WrapMethod(method=RELEASE)
        private void aci$starvedHoldFinish(ManasSkillInstance i,int key,int m,boolean skip,Operation<Void> stock){
            ScopedStarvedCorrosion.dispatchRelease(((SkillStorage)(Object)this).getOwner(),i,key,m,skip,()->stock.call(i,key,m,skip));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=READ))
        private Object aci$confirmedNativeStarvedActivation(Changeable<?> v,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedStarvedCorrosion.selected(((SkillStorage)(Object)this).getOwner(),requested,stock.call(v),true);
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+"Lio/github/manasmods/manascore/skill/api/ManasSkill;II)V"))
        private void aci$starvedStockHeldRecord(LivingEntity a,ManasSkill s,int key,int mode,Operation<Void> stock){
            ScopedStarvedCorrosion.createHold(a,s,key,mode,()->stock.call(a,s,key,mode));
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=READ,ordinal=0))
        private Object aci$confirmedNativeStarvedRelease(Changeable<?> v,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedStarvedCorrosion.selected(((SkillStorage)(Object)this).getOwner(),requested,stock.call(v),false);
        }
    }

    @Mixin(value=ManasSkill.class,remap=false)
    abstract class Attribute{
        @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target=RM))
        private boolean aci$noUnownedStarvedRemoval(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
                                                    ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedStarvedCorrosion.attrRemoveBefore(a,i,mode,stat,id,()->stock.call(stat,id));
        }
        @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target=ATTR+"addOrUpdateTransientModifier("+MODIFIER+")V"))
        private void aci$entireNativeStarvedSlow(AttributeInstance stat,AttributeModifier m,Operation<Void> stock,
                                               ManasSkillInstance i,LivingEntity a,int mode){
            ScopedStarvedCorrosion.attrAdd(a,i,mode,stat,m,()->stock.call(stat,m));
        }
        @WrapOperation(method="removeAttributeModifiers",require=1,at=@At(value="INVOKE",target=RM))
        private boolean aci$exactStarvedTransientRelease(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
                                                         ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedStarvedCorrosion.attrRelease(a,i,mode,stat,id,()->stock.call(stat,id));
        }
    }
}
