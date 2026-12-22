package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedAbnormallyLucky;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedAbnormallyLuckyMixins {
    private static final String STAT="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    private static final String LIVING="Lnet/minecraft/world/entity/LivingEntity;";
    @Pseudo @Mixin(targets=ScopedAbnormallyLucky.IMPL,remap=false)
    static abstract class Provider implements ScopedAbnormallyLucky.Woven {
        @WrapOperation(method="onToggleOn",require=3,at=@At(value="INVOKE",
            target=STAT+"addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$actualLuckyAttributes(AttributeInstance stat,AttributeModifier mod,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a){
            ScopedAbnormallyLucky.put(a,i,stat,mod,()->stock.call(stat,mod));
        }
        @WrapOperation(method="onToggleOff",require=3,at=@At(value="INVOKE",
            target=STAT+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$removeOnlyActualLuckyAttributes(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a){
            return ScopedAbnormallyLucky.remove(a,i,stat,id,()->stock.call(stat,id));
        }
        @WrapMethod(method="onTick")
        private void aci$noBorrowedPractice(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedAbnormallyLucky.nativeTick(i,a,()->stock.call(i,a));
        }
    }
    @Mixin(value=TensuraTamableEntity.class,remap=false)
    static abstract class Contact {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$realGoblinDamage(Entity t,DamageSource raw,float amount,Operation<Boolean> stock){
            return ScopedAbnormallyLucky.contact((Mob)(Object)this,t,raw,amount,()->stock.call(t,raw,amount));
        }
    }
    @Pseudo @Mixin(targets="dev.shadowsoffire.apothic_attributes.impl.AttributeEvents",remap=false)
    static abstract class RealCrit {
        @WrapOperation(method="apothCriticalStrike",require=2,at=@At(value="INVOKE",
            target=LIVING+"getAttributeValue(Lnet/minecraft/core/Holder;)D"))
        private double aci$sampleExactOriginalAttackerCrit(LivingEntity a,Holder<Attribute> key,Operation<Double> stock,
                LivingIncomingDamageEvent e){
            return ScopedAbnormallyLucky.chanceRead(a,key,e,()->stock.call(a,key));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Save {
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
        private ListTag aci$privateCritSampleNoSave(AttributeMap attrs,Operation<ListTag> stock){
            return ScopedAbnormallyLucky.saveAttrs((LivingEntity)(Object)this,stock.call(attrs));
        }
    }
    private ScopedAbnormallyLuckyMixins(){}
}

