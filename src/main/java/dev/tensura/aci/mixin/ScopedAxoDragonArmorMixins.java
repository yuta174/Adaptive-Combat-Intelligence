package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAxoDragonArmor;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedAxoDragonArmorMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String D="Lnet/minecraft/world/damagesource/DamageSource;";
    String A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    String ARMOR="getDamageAfterArmorAbsorb("+D+"F)F";

    @Pseudo @Mixin(targets={ScopedAxoDragonArmor.STEEL,ScopedAxoDragonArmor.WATER,ScopedAxoDragonArmor.FIRE,ScopedAxoDragonArmor.POISON},remap=false)
    abstract class Provider implements ScopedAxoDragonArmor.Woven {
        @WrapMethod(method="onToggleOn("+I+L+")V")
        private void aci$enteredOwnedOn(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedAxoDragonArmor.provider(i,a,true,()->stock.call(i,a));
        }
        @WrapMethod(method="onToggleOff("+I+L+")V")
        private void aci$enteredOwnedOff(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedAxoDragonArmor.provider(i,a,false,()->stock.call(i,a));
        }
        @WrapOperation(method="onToggleOn("+I+L+")V",require=2,at=@At(value="INVOKE",
            target=A+"addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$dualNativeDragonArmor(AttributeInstance a,AttributeModifier m,Operation<Void> stock,
                                              ManasSkillInstance i,LivingEntity actor){
            ScopedAxoDragonArmor.add(i,actor,a,m,()->stock.call(a,m));
        }
        @WrapOperation(method="onToggleOff("+I+L+")V",require=2,at=@At(value="INVOKE",
            target=A+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$onlyExactDragonArmorOff(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock,
                                                   ManasSkillInstance i,LivingEntity actor){
            return ScopedAxoDragonArmor.removeProvider(i,actor,a,id,()->stock.call(a,id));
        }
    }

    @Mixin(value=LivingEntity.class,remap=false)
    abstract class Armor {
        @WrapOperation(method=ARMOR,require=1,at=@At(value="INVOKE",target=L+"getArmorValue()I"))
        private int aci$actualDragonArmor(LivingEntity t,Operation<Integer> stock,DamageSource d,float damage){
            return ScopedAxoDragonArmor.readArmor(t,d,damage,()->stock.call(t));
        }
        @WrapOperation(method=ARMOR,require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb("+L+"F"+D+"FF)F"))
        private float aci$onlyOriginalNativeArmorCalculation(LivingEntity t,float damage,DamageSource d,float armor,float toughness,Operation<Float> stock){
            return ScopedAxoDragonArmor.formula(t,d,damage,armor,toughness,(a,b)->stock.call(t,damage,d,a,b));
        }
    }
}
