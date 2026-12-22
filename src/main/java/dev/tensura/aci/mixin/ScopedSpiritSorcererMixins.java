package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSpiritSorcerer;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

public final class ScopedSpiritSorcererMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String DATA="Lcom/sammy/malum/common/data/attachment/SoulWardData;";
    private static final String EV="Lcom/sammy/malum/core/systems/events/ModifySoulWardPropertiesEvent;";
    private static final String PRE="Lnet/neoforged/neoforge/event/entity/living/LivingDamageEvent$Pre;";
    private static final String SHIELD="shieldPlayer("+PRE+")V";

    @Pseudo @Mixin(targets=ScopedSpiritSorcerer.TYPE,remap=false)
    static abstract class Provider implements ScopedSpiritSorcerer.Woven {
        @WrapOperation(method="onToggleOn("+M+L+")V",require=2,at=@At(value="INVOKE",target=
            A+"addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$ownedNativeCapacityAndIntegrity(AttributeInstance a,AttributeModifier m,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity d){
            ScopedSpiritSorcerer.add(i,d,a,m,()->stock.call(a,m));
        }
        @WrapOperation(method="onToggleOff("+M+L+")V",require=2,at=@At(value="INVOKE",target=A+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$onlyExactOwnAttr(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity d){
            return ScopedSpiritSorcerer.remove(i,d,a,id,()->stock.call(a,id));
        }
    }
    @Pseudo @Mixin(targets="com.sammy.malum.core.handlers.SoulWardHandler",remap=false)
    static abstract class MalumWard {
        @WrapOperation(method="entityTick(Lnet/neoforged/neoforge/event/tick/EntityTickEvent$Pre;)V",require=1,
            at=@At(value="INVOKE",target=DATA+"tickData("+L+")V"))
        private static void aci$observedGenuineNativeCharge(@Coerce Object data,LivingEntity d,Operation<Void> stock){
            ScopedSpiritSorcerer.nativeRecharge(data,d,()->stock.call(data,d));
        }
        @WrapMethod(method=SHIELD)
        private static void aci$stockChargedOriginalWard(LivingDamageEvent.Pre e,Operation<Void> stock){
            ScopedSpiritSorcerer.nativeHandler(e,()->stock.call(e));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=L+"getData(Ljava/util/function/Supplier;)Ljava/lang/Object;"))
        private static Object aci$bindRealAttachment(LivingEntity d,Supplier<?> key,Operation<Object> stock){
            return ScopedSpiritSorcerer.actualData(d,key,()->stock.call(d,key));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=L+"getAttributeValue(Lnet/minecraft/core/Holder;)D"))
        private static double aci$nativeIntegrityRead(LivingEntity d,Holder<Attribute> key,Operation<Double> stock){
            return ScopedSpiritSorcerer.integrity(d,key,()->stock.call(d,key));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=
            "Lteam/lodestar/lodestone/handlers/ItemEventHandler;getEventResponders("+L+")Ljava/util/List;"))
        private static List<?> aci$genuineResponderList(LivingEntity a,Operation<List<?>> stock){
            return ScopedSpiritSorcerer.responders(a,()->stock.call(a));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=EV+"getNewPhysicalDamageAbsorption()D"))
        private static double aci$physicalNativeAbsorption(@Coerce Object e,Operation<Double> stock){
            return ScopedSpiritSorcerer.physicalAbsorption(e,()->stock.call(e));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=EV+"getNewIntegrity()D"))
        private static double aci$originalAfterStockEvents(@Coerce Object e,Operation<Double> stock){
            return ScopedSpiritSorcerer.actualIntegrity(e,()->stock.call(e));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=DATA+"reduceSoulWard(D)V"))
        private static void aci$realWardDebit(@Coerce Object data,double n,Operation<Void> stock){
            ScopedSpiritSorcerer.realDebit(data,n,()->stock.call(data,n));
        }
        @WrapOperation(method=SHIELD,require=1,at=@At(value="INVOKE",target=PRE+"setNewDamage(F)V"))
        private static void aci$actualNativeDamage(LivingDamageEvent.Pre e,float amount,Operation<Void> stock){
            ScopedSpiritSorcerer.nativeDamage(e,amount,()->stock.call(e,amount));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Save {
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
        private ListTag aci$omitExactBorrowedWardModifiers(AttributeMap attr,Operation<ListTag> stock){
            return ScopedSpiritSorcerer.saveAttrs((LivingEntity)(Object)this,stock.call(attr));
        }
    }
    private ScopedSpiritSorcererMixins(){}
}
