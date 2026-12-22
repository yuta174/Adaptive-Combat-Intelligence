package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFourthWall;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.StarvedSkill;
import io.github.manasmods.tensura.handler.DamagingHandler;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedFourthWallMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;",
        H="Lnet/minecraft/core/Holder;",
        SOURCE="lambda$init$4("+L+D+"F)V";
    @Mixin(value=StarvedSkill.class,remap=false)
    static abstract class Origin{
        @WrapOperation(method="onHeld("+I+L+"II)Z",require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private boolean aci$firstNativePulseOnly(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a,int elapsed,int mode){
            return ScopedFourthWall.pulse(i,a,t,d,amount,elapsed,mode,()->stock.call(t,d,amount));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Boundary{
        @WrapOperation(method="actuallyHurt",require=1,at=@At(value="INVOKE",target=
            "Lnet/neoforged/neoforge/common/CommonHooks;onLivingDamagePost("+L+"Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)V"))
        private void aci$actualNativePulsePost(LivingEntity t,DamageContainer d,Operation<Void> stock){
            ScopedFourthWall.post(t,d,()->stock.call(t,d));
        }
        @WrapMethod(method="getAttributeValue("+H+")D")
        private double aci$noUnrelatedFourthWallRead(Holder<Attribute> key,Operation<Double> stock){
            return ScopedFourthWall.protectedRead((LivingEntity)(Object)this,key,()->stock.call(key));
        }
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
        private ListTag aci$noForeignFourthWallSave(AttributeMap stat,Operation<ListTag> stock){
            return ScopedFourthWall.saveAttrs((LivingEntity)(Object)this,stock.call(stat));
        }
    }
    @Mixin(value=DamagingHandler.class,remap=false)
    static abstract class RealMastery{
        @WrapOperation(method=SOURCE,require=1,at=@At(value="INVOKE",target=L+"getAttributeValue("+H+")D"))
        private static double aci$actualStockMasteryGain(LivingEntity a,Holder<Attribute> key,Operation<Double> stock,
                LivingEntity t,DamageSource d,float amount){
            return ScopedFourthWall.mastery(a,key,t,d,amount,()->stock.call(a,key));
        }
        @WrapOperation(method=SOURCE,require=1,at=@At(value="INVOKE",target=I+"addMasteryPoint("+L+"D)V"))
        private static void aci$actualInPlaceProgress(ManasSkillInstance i,LivingEntity a,double gain,Operation<Void> stock,
                LivingEntity t,DamageSource d,float amount){
            ScopedFourthWall.award(i,a,gain,t,d,amount,approved->stock.call(i,a,approved));
        }
    }
    @Pseudo @Mixin(targets=ScopedFourthWall.IMPL,remap=false)
    static abstract class Provider implements ScopedFourthWall.Woven{
        @WrapMethod(method="onToggleOn")
        private void aci$realFourthWallOn(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedFourthWall.toggle(i,a,true,()->stock.call(i,a));
        }
        @WrapMethod(method="onToggleOff")
        private void aci$realFourthWallOff(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedFourthWall.toggle(i,a,false,()->stock.call(i,a));
        }
        @WrapOperation(method="onToggleOn",require=2,at=@At(value="INVOKE",target=
            A+"addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$realFourthWallAttributes(AttributeInstance stat,AttributeModifier mod,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedFourthWall.put(a,i,stat,mod,()->stock.call(stat,mod));
        }
        @WrapOperation(method="onToggleOff",require=2,at=@At(value="INVOKE",target=A+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$exactFourthWallAttributesOnly(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedFourthWall.remove(a,i,stat,id,()->stock.call(stat,id));
        }
    }
    private ScopedFourthWallMixins(){}
}
