package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCookTouch;
import dev.tensura.aci.ScopedActionSlotMask;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class ScopedCookTouchMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String S="Lio/github/manasmods/manascore/skill/api/ManasSkill;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    private static final String M="Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;";
    private static final String TAG="Lnet/minecraft/nbt/CompoundTag;";
    private static final String PRESS="onPressed("+I+L+"II)V",TOUCH="onTouchEntity("+I+L+L+D+C+")Z",START="startHoldSkill("+I+"II)Z";
    private static final String BIT=TAG+"putBoolean(Ljava/lang/String;Z)V";
    private ScopedCookTouchMixins(){}

    // Nightmare's pinned priority-917 mixin overwrites onTouchEntity. We wrap the actual resulting body.
    @Pseudo @Mixin(targets=ScopedCookTouch.CLASS,priority=950,remap=false)
    abstract static class Provider implements ScopedCookTouch.Woven {
        @WrapMethod(method=PRESS)
        private void aci$cookNativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedCookTouch.press(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onDamageEntity("+I+L+L+D+C+")Z")
        private boolean aci$borrowedSlotDoesNotEnableBarrierDestruction(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource raw,
                Changeable<Float> box,Operation<Boolean> stock){
            return !ScopedCookTouch.allowBarrierPassive(i)||stock.call(i,a,t,raw,box);
        }
        @WrapMethod(method=TOUCH)
        private boolean aci$cookNativeContact(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource raw,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedCookTouch.provider(i,a,t,raw,box,()->stock.call(i,a,t,raw,box));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=BIT))
        private void aci$exactStockArm(CompoundTag tag,String key,boolean value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedCookTouch.stockArm(tag,key,value,i,a,true,()->stock.call(tag,key,value));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=BIT))
        private void aci$exactStockConsume(CompoundTag tag,String key,boolean value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedCookTouch.stockArm(tag,key,value,i,a,false,()->stock.call(tag,key,value));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=A+"removeModifier("+M+")V"))
        private void aci$noForeignCookModifierRemoval(AttributeInstance a,AttributeModifier mod,Operation<Void> stock,ManasSkillInstance i){
            if(ScopedCookTouch.noForeignRemoval(a,mod,i))stock.call(a,mod);
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=A+"addOrReplacePermanentModifier("+M+")V"))
        private void aci$exactStockMaxHealthDecrease(AttributeInstance a,AttributeModifier mod,Operation<Void> stock,ManasSkillInstance i){
            ScopedCookTouch.attribute(a,mod,i,()->stock.call(a,mod));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+")V"))
        private void aci$onlyRealSurvivingTouchMastery(ManasSkillInstance owner,LivingEntity a,Operation<Void> stock,ManasSkillInstance i,LivingEntity caster){
            ScopedCookTouch.aftermath(i,0,owner==i&&a==caster,()->stock.call(owner,a));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$exactStockOneTick(ManasSkillInstance owner,int ticks,int mode,Operation<Void> stock,ManasSkillInstance i){
            ScopedCookTouch.aftermath(i,1,owner==i&&ticks==1&&mode==0,()->stock.call(owner,ticks,mode));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
        private void aci$onlyRealDebuffSound(Level w,Player except,BlockPos p,SoundEvent tone,SoundSource bus,float volume,float pitch,
                Operation<Void> stock,ManasSkillInstance i,LivingEntity a,LivingEntity t){
            ScopedCookTouch.aftermath(i,2,w==a.level()&&t.level()==w&&except==null&&t.blockPosition().equals(p)&&tone!=null
                &&bus==SoundSource.AMBIENT&&volume==.5F&&pitch==1F,()->stock.call(w,except,p,tone,bus,volume,pitch));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class NativeStart {
        @WrapMethod(method=START)
        private boolean aci$actualCookInputFrame(ManasSkillInstance i,int key,int mode,Operation<Boolean> stock){
            return ScopedCookTouch.start((SkillStorage)(Object)this,i,key,mode,()->stock.call(i,key,mode));
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",target=C+"get()Ljava/lang/Object;"))
        private Object aci$actualLateCookSkill(Changeable<?> box,Operation<Object> stock,ManasSkillInstance i,int key,int mode){
            return ScopedCookTouch.selected((SkillStorage)(Object)this,i,key,mode,stock.call(box));
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",
          target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+S+"II)V"))
        private void aci$observeOnlyRealCookRecord(LivingEntity a,ManasSkill s,int mode,int key,Operation<Void> stock){
            ScopedCookTouch.nativeRecord((SkillStorage)(Object)this,a,s,mode,key,()->stock.call(a,s,mode,key));
        }
    }
    @Mixin(value=AbilitySlot.class,remap=false)
    abstract static class SlotState {
        @WrapMethod(method="serialize()"+TAG)
        private CompoundTag aci$borrowedCookSlotDoesNotPersist(Operation<CompoundTag> stock){
            var self=(AbilitySlot)(Object)this;
            return ScopedActionSlotMask.serialize(self,()->ScopedCookTouch.serializeSlot(self,stock::call));
        }
        @Inject(method="setSkill("+S+")V",at=@At("HEAD"),require=1)
        private void aci$foreignSkill(ManasSkill s,CallbackInfo ci){ScopedActionSlotMask.foreign((AbilitySlot)(Object)this);ScopedCookTouch.foreignSlot((AbilitySlot)(Object)this);}
        @Inject(method="setMode(I)V",at=@At("HEAD"),require=1)
        private void aci$foreignMode(int mode,CallbackInfo ci){ScopedActionSlotMask.foreign((AbilitySlot)(Object)this);ScopedCookTouch.foreignSlot((AbilitySlot)(Object)this);}
        @Inject(method="setSkillAndMode("+S+"I)V",at=@At("HEAD"),require=1)
        private void aci$foreignPair(ManasSkill s,int mode,CallbackInfo ci){ScopedActionSlotMask.foreign((AbilitySlot)(Object)this);ScopedCookTouch.foreignSlot((AbilitySlot)(Object)this);}
        @Inject(method="deserialize("+TAG+")V",at=@At("HEAD"),require=1)
        private void aci$foreignDecode(CompoundTag in,CallbackInfo ci){ScopedActionSlotMask.foreign((AbilitySlot)(Object)this);ScopedCookTouch.foreignSlot((AbilitySlot)(Object)this);}
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract static class StoreArm {
        @Inject(method="setTag("+TAG+")V",at=@At("HEAD"),require=1)
        private void aci$invalidateForeignReplacement(CompoundTag newTag,CallbackInfo ci){
            ScopedCookTouch.replaceTag((ManasSkillInstance)(Object)this);
        }
        @WrapOperation(method="serialize("+TAG+")"+TAG,require=1,at=@At(value="INVOKE",target=TAG+"copy()"+TAG))
        private CompoundTag aci$noBorrowedCookArmInSavedBook(CompoundTag tag,Operation<CompoundTag> stock){
            return ScopedCookTouch.savedTag((ManasSkillInstance)(Object)this,tag,stock.call(tag));
        }
    }
    @Mixin(value=CompoundTag.class,remap=false)
    abstract static class ObserveTag {
        @Inject(method="putBoolean(Ljava/lang/String;Z)V",at=@At("HEAD"),require=1)
        private void aci$watchCookBoolean(String key,boolean v,CallbackInfo ci){ScopedCookTouch.tagWrite((CompoundTag)(Object)this,key);}
        @Inject(method="put(Ljava/lang/String;Lnet/minecraft/nbt/Tag;)Lnet/minecraft/nbt/Tag;",at=@At("HEAD"),require=1)
        private void aci$watchCookTag(String key,Tag v,CallbackInfoReturnable<Tag> ci){ScopedCookTouch.tagWrite((CompoundTag)(Object)this,key);}
        @Inject(method="remove(Ljava/lang/String;)V",at=@At("HEAD"),require=1)
        private void aci$watchCookRemoval(String key,CallbackInfo ci){ScopedCookTouch.tagWrite((CompoundTag)(Object)this,key);}
    }
    @Mixin(value=AttributeInstance.class,remap=false)
    abstract static class ProvisionalStat {
        @WrapOperation(method="addOrReplacePermanentModifier("+M+")V",require=1,
          at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private Object aci$actualNativeCookPersistencePoint(Map<?,?> map,Object key,Object value,Operation<Object> stock){
            return ScopedCookTouch.nativePermanentMap((AttributeInstance)(Object)this,map,key,value,()->stock.call(map,key,value));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    abstract static class FinalHealth {
        @WrapOperation(method="actuallyHurt("+D+"F)V",require=1,at=@At(value="INVOKE",target=L+"setHealth(F)V"))
        private void aci$genuineSurvivingCookReceipt(LivingEntity recipient,float health,Operation<Void> stock,DamageSource raw,float initial){
            ScopedCookTouch.healthWrite(recipient,raw,health,()->stock.call(recipient,health));
        }
    }
}
