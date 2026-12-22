package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCompanionDragonForce;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public interface ScopedCompanionDragonForceMixins {
    String WM="com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic";
    String SM="com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic";
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String PW="Lcom/github/hvnbael/trnightmare/ability/magic/light/dragon/WhiteDragonMagic;power("+L+")F";
    String PS="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic;power("+L+")F";
    String SPLIT="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;"+L+"Lnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;F)Z";
    @Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonToggleMagic",
        "com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonToggleMagic"},remap=false)
    abstract class Toggles implements ScopedCompanionDragonForce.Woven {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
        private boolean aci$trueForceBill(LivingEntity a,double ap,double mp,Operation<Boolean> stock,ManasSkillInstance i){
            return ScopedCompanionDragonForce.bill(a,i,ap,mp,()->stock.call(a,ap,mp));
        }
        @Inject(method={"onTick","tickEveryTick"},at=@At("HEAD"),cancellable=true,require=2)
        private void aci$noMidImpactTick(ManasSkillInstance i,LivingEntity a,CallbackInfo ci){
            if(!ScopedCompanionDragonForce.nativeTick(a,i))ci.cancel();
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonToggleMagic",remap=false)
    abstract class WhiteToggle {
        @WrapOperation(method={"onToggleOn","onToggleOff"},require=2,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/light/dragon/WhiteDragonMagic;track("+L+")V"))
        private void aci$noPersistentCosmeticHandle(LivingEntity a,Operation<Void> stock){
            if(ScopedCompanionDragonForce.trackNative(a))stock.call(a);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonToggleMagic",remap=false)
    abstract class ShadowToggle {
        @WrapOperation(method={"onToggleOn","onToggleOff"},require=2,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic;track("+L+")V"))
        private void aci$noPersistentCosmeticHandle(LivingEntity a,Operation<Void> stock){
            if(ScopedCompanionDragonForce.trackNative(a))stock.call(a);
        }
    }
    @Pseudo @Mixin(targets=WM,remap=false)
    abstract class White {
        @WrapMethod(method="forceOn")
        private static boolean aci$onlyThisPowerRead(LivingEntity a,Operation<Boolean> stock){
            return ScopedCompanionDragonForce.forceNative(a,true,()->stock.call(a));
        }
        @WrapOperation(method="hurt",require=1,at=@At(value="INVOKE",target=PW))
        private static float aci$realForcePower(LivingEntity a,Operation<Float> stock,WhiteDragonMagic.Cast c,LivingEntity t){
            return ScopedCompanionDragonForce.power(a,t,c.instance(),c,true,()->stock.call(a));
        }
        @WrapOperation(method="hurt",require=1,at=@At(value="INVOKE",target=SPLIT))
        private static boolean aci$originalWhiteDamage(Magic m,ManasSkillInstance i,LivingEntity a,Entity t,ResourceKey<?> k,float raw,Operation<Boolean> stock){
            return ScopedCompanionDragonForce.damageCall(a,t,i,true,()->stock.call(m,i,a,t,k,raw));
        }
    }
    @Pseudo @Mixin(targets=SM,remap=false)
    abstract class Shadow {
        @WrapMethod(method="forceOn")
        private static boolean aci$onlyThisPowerRead(LivingEntity a,Operation<Boolean> stock){
            return ScopedCompanionDragonForce.forceNative(a,false,()->stock.call(a));
        }
        @WrapOperation(method="hurt",require=1,at=@At(value="INVOKE",target=PS))
        private static float aci$realForcePower(LivingEntity a,Operation<Float> stock,ShadowDragonMagic.Cast c,LivingEntity t){
            return ScopedCompanionDragonForce.power(a,t,c.instance(),c,false,()->stock.call(a));
        }
        @WrapOperation(method="hurt",require=1,at=@At(value="INVOKE",target=SPLIT))
        private static boolean aci$originalShadowDamage(Magic m,ManasSkillInstance i,LivingEntity a,Entity t,ResourceKey<?> k,float raw,Operation<Boolean> stock){
            return ScopedCompanionDragonForce.damageCall(a,t,i,false,()->stock.call(m,i,a,t,k,raw));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract class Serialize {
        @WrapOperation(method="serialize",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
        private void aci$doNotSaveTemporaryForce(CompoundTag tag,String key,boolean value,Operation<Void> stock){
            stock.call(tag,key,ScopedCompanionDragonForce.serialized((ManasSkillInstance)(Object)this,key,value));
        }
    }
}
