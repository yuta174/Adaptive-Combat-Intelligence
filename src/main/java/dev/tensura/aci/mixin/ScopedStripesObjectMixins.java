package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedStripesObject;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedStripesObjectMixins {
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String REACT="onTakenDamage("+M+L+D+C+")Z";
    private static final String PRESS="onPressed("+M+L+"II)V";
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Melee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z"))
        private boolean aci$actualStripesOriginalMelee(Entity d,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedStripesObject.melee((Entity)(Object)this,d,source,raw,()->stock.call(d,source,raw));
        }
    }
    @Pseudo @Mixin(targets=ScopedStripesObject.IMPL,remap=false)
    static abstract class Skill {
        @WrapMethod(method=PRESS)
        private void aci$observeOnlyNativeObjectPress(ManasSkillInstance i,LivingEntity d,int key,int mode,Operation<Void> stock){
            ScopedStripesObject.press(i,d,key,mode,()->stock.call(i,d,key,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+M+"I)Z"))
        private boolean aci$realObjectDebit(LivingEntity d,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedStripesObject.energy(d,i,mode,()->stock.call(d,i,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,
            target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
        private void aci$writeActualObjectMarker(CompoundTag t,String key,boolean on,Operation<Void> stock,ManasSkillInstance i,LivingEntity d){
            ScopedStripesObject.marker(i,d,t,key,on,()->stock.call(t,key,on));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,target=M+"setCoolDown(II)V"))
        private void aci$keepActualObjectCooldown(ManasSkillInstance i,int secs,int mode,Operation<Void> stock,ManasSkillInstance input,LivingEntity d){
            ScopedStripesObject.cooldown(i,d,secs,mode,()->stock.call(i,secs,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,target=M+"addMasteryPoint("+L+")V"))
        private void aci$actualObjectMasteryOnlyOnOwnedReaction(ManasSkillInstance i,LivingEntity d,Operation<Void> stock){
            ScopedStripesObject.mastery(i,d,()->stock.call(i,d));
        }
        @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;getBoolean(Ljava/lang/String;)Z"))
        private boolean aci$objectVisibleOnlyInOriginalCallback(CompoundTag t,String key,Operation<Boolean> stock,
                        ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> amount){
            return ScopedStripesObject.visible(i,d,s,amount,t,key,stock.call(t,key));
        }
        @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",ordinal=0,target=C+"set(Ljava/lang/Object;)V"))
        private void aci$onlyNativeFirstObjectScalar(Changeable<?> box,Object n,Operation<Void> stock,
                        ManasSkillInstance i,LivingEntity d,DamageSource s){
            ScopedStripesObject.scalar(i,d,s,box,n,()->stock.call(box,n));
        }
    }
    @Mixin(value=EnergyHelper.class,remap=false)
    static abstract class Energy {
        private static final String COST="isOutOfEnergy("+L+"DD)Z";
        @WrapOperation(method=COST,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/ep/IExistence;setAura(D)V"))
        private static void aci$exactOriginalAuraNeutralDebit(IExistence e,double n,Operation<Void> stock,LivingEntity d,double aura,double mp){
            ScopedStripesObject.debit(d,e,n,false,aura,mp,()->stock.call(e,n));
        }
        @WrapOperation(method=COST,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
        private static void aci$exactOriginalObjectMpDebit(IExistence e,double n,Operation<Void> stock,LivingEntity d,double aura,double mp){
            ScopedStripesObject.debit(d,e,n,true,aura,mp,()->stock.call(e,n));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    static abstract class Save {
        @WrapOperation(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;copy()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$serializeEverythingButTemporaryObject(CompoundTag tag,Operation<CompoundTag> stock){
            return ScopedStripesObject.saved((ManasSkillInstance)(Object)this,tag,()->stock.call(tag));
        }
    }
    private ScopedStripesObjectMixins(){}
}
