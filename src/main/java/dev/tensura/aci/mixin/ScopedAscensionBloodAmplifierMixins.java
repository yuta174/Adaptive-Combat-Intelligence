package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedAscensionBloodAmplifier;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.api.Skills;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

public final class ScopedAscensionBloodAmplifierMixins {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String SKILLS="Lio/github/manasmods/manascore/skill/api/Skills;";
    private static final String CALC="Lio/github/manasmods/manascore/skill/api/SkillEvents$SkillDamageCalculationEvent;";
    private static final String E="Ldev/architectury/event/EventResult;";
    private static final String DAMAGE="onDamageEntity("+M+L+L+D+C+")Z";
    private static final String ON="onToggleOn("+M+L+")V";
    private static final String TICK="onTick("+M+L+")V";
    private ScopedAscensionBloodAmplifierMixins(){}

    @Mixin(value=TensuraDamageHelper.class,remap=false)
    abstract static class Component {
        @WrapOperation(method="hurtDouble(Lnet/minecraft/world/entity/Entity;"+D+"F"+D+"F)Z",require=2,
            at={@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z",ordinal=1),
                @At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z",ordinal=2)})
        private static boolean aci$realSecondComponent(Entity t,DamageSource source,float amount,Operation<Boolean> stock){
            return ScopedAscensionBloodAmplifier.component(t,source,amount,()->stock.call(t,source,amount));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract static class ManasPre {
        @WrapOperation(method="lambda$init$2("+L+D+C+")"+E,require=1,
            slice=@Slice(from=@At(value="FIELD",target="Lio/github/manasmods/manascore/skill/api/SkillEvents;SKILL_DAMAGE_PRE_CALCULATION:Ldev/architectury/event/Event;"),
                         to=@At(value="FIELD",target="Lio/github/manasmods/manascore/skill/api/SkillEvents;SKILL_DAMAGE_CALCULATION:Ldev/architectury/event/Event;")),
            at=@At(value="INVOKE",target=CALC+"calculate("+SKILLS+L+D+C+")"+E))
        private static EventResult aci$actualOriginalDamageBox(SkillEvents.SkillDamageCalculationEvent ev,Skills receiver,LivingEntity t,
                DamageSource source,Changeable<Float> box,Operation<EventResult> stock){
            return ScopedAscensionBloodAmplifier.pre(receiver,t,source,box,()->stock.call(ev,receiver,t,source,box));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    abstract static class Learned {
        @WrapOperation(method="lambda$init$3("+SKILLS+L+D+C+")"+E,require=1,
            at=@At(value="INVOKE",target=M+"onDamageEntity("+L+L+D+C+")Z"))
        private static boolean aci$actualLearnedAmplifier(ManasSkillInstance i,LivingEntity a,LivingEntity t,
                DamageSource source,Changeable<Float> box,Operation<Boolean> stock){
            return ScopedAscensionBloodAmplifier.learned(i,a,t,source,box,()->stock.call(i,a,t,source,box));
        }
    }

    @Pseudo @Mixin(targets=ScopedAscensionBloodAmplifier.TYPE,remap=false)
    abstract static class Provider implements ScopedAscensionBloodAmplifier.ProviderWoven {
        @WrapMethod(method=DAMAGE)
        private boolean aci$realStockBloodAmplifier(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedAscensionBloodAmplifier.provider(i,a,t,source,box,()->stock.call(i,a,t,source,box));
        }
        @WrapOperation(method=DAMAGE,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$onlyOriginalNativeScalar(Changeable<?> box,Object value,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source){
            if(ScopedAscensionBloodAmplifier.scalar(i,a,t,source,box,value))stock.call(box,value);
        }
        @WrapMethod(method=ON)
        private void aci$exactStockToggle(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedAscensionBloodAmplifier.onToggle(i,a,()->stock.call(i,a));
        }
        @WrapOperation(method=ON,require=1,at=@At(value="INVOKE",target=M+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$privateStockTickerSnapshot(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedAscensionBloodAmplifier.tickerTag(i,()->stock.call(i));
        }
        @WrapOperation(method=ON,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putInt(Ljava/lang/String;I)V"))
        private void aci$actualNativeZeroTicker(CompoundTag tag,String key,int value,Operation<Void> stock){
            ScopedAscensionBloodAmplifier.tickerWrite(tag,key,value,()->stock.call(tag,key,value));
        }
        @WrapMethod(method=TICK)
        private void aci$dontAdvancePassiveTicksInOneHit(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedAscensionBloodAmplifier.canRunTick(i,a))stock.call(i,a);
        }
    }
}
