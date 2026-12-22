package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedCriticalBlessing;
import io.github.manasmods.manascore.attribute.api.AttributeEvents;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedCriticalBlessingMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        E="Lnet/minecraft/world/entity/Entity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        C="Lio/github/manasmods/manascore/network/api/util/Changeable;",
        A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;",
        IN="Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;",
        ROLL="applyEntityCrit("+IN+")V";
    @Mixin(value=TensuraTamableEntity.class,remap=false)
    static abstract class Contact {
        @WrapOperation(method="doHurtTarget("+E+"F)Z",require=1,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"))
        private boolean aci$realCriticalGoblinContact(Entity t,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedCriticalBlessing.contact((Mob)(Object)this,t,d,amount,()->stock.call(t,d,amount));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.manascore.attribute.neoforge.NeoForgeCommonEventInvoker",remap=false)
    static abstract class StockCrit{
        @WrapMethod(method=ROLL)
        private static void aci$originalNonPlayerCrit(LivingIncomingDamageEvent e,Operation<Void> stock){
            ScopedCriticalBlessing.roll(e,()->stock.call(e));
        }
        @WrapOperation(method=ROLL,require=2,at=@At(value="INVOKE",target=L+"getAttributeValue(Lnet/minecraft/core/Holder;)D"))
        private static double aci$bothAuthoredCritReads(LivingEntity a,Holder<Attribute> key,Operation<Double> stock,LivingIncomingDamageEvent e){
            return ScopedCriticalBlessing.authoredRead(a,key,e,()->stock.call(a,key));
        }
        @WrapOperation(method=ROLL,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/attribute/api/AttributeEvents$CriticalAttackChanceEvent;applyCrit("+L+E+"F"+C+C+")Ldev/architectury/event/EventResult;"))
        private static EventResult aci$nativeCritEventAndVeto(AttributeEvents.CriticalAttackChanceEvent ev,LivingEntity a,Entity t,float f,
                Changeable<Float> m,Changeable<Double> q,Operation<EventResult> stock,LivingIncomingDamageEvent e){
            return ScopedCriticalBlessing.event(e,a,t,f,m,q,(mult,chance)->stock.call(ev,a,t,f,mult,chance));
        }
        @WrapOperation(method=ROLL,require=2,at=@At(value="INVOKE",target=C+"get()Ljava/lang/Object;"))
        private static Object aci$nativeRollAndDamageUseSameBoxes(Changeable<?> box,Operation<Object> stock,LivingIncomingDamageEvent e){
            return stock.call(ScopedCriticalBlessing.value(e,box));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class ReadBoundary{
        @WrapMethod(method="getAttributeValue(Lnet/minecraft/core/Holder;)D")
        private double aci$noForeignCriticalSample(Holder<Attribute> key,Operation<Double> stock){
            return ScopedCriticalBlessing.protectedRead((LivingEntity)(Object)this,key,()->stock.call(key));
        }
    }
    @Pseudo @Mixin(targets=ScopedCriticalBlessing.TYPE,remap=false)
    static abstract class Provider implements ScopedCriticalBlessing.Woven {
        @WrapMethod(method="onToggleOn")
        private void aci$stockCriticalOn(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedCriticalBlessing.provider(i,a,true,()->stock.call(i,a));
        }
        @WrapMethod(method="onToggleOff")
        private void aci$stockCriticalOff(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedCriticalBlessing.provider(i,a,false,()->stock.call(i,a));
        }
        @WrapMethod(method="onTick")
        private void aci$noBorrowedPeriodicMutation(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedCriticalBlessing.tick(i,a,()->stock.call(i,a));
        }
        @WrapOperation(method="syncAttributes",require=2,at=@At(value="INVOKE",target=
            A+"addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$receiveRealCriticalModifier(AttributeInstance stat,AttributeModifier mod,Operation<Void> stock,LivingEntity a){
            ScopedCriticalBlessing.put(a,stat,mod,()->stock.call(stat,mod));
        }
        @WrapOperation(method={"syncAttributes","removeAttributes"},require=4,at=@At(value="INVOKE",target=
            A+"removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$neverRemoveForeignCritical(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,LivingEntity a){
            return ScopedCriticalBlessing.remove(a,stat,id,()->stock.call(stat,id));
        }
    }
    private ScopedCriticalBlessingMixins(){}
}
