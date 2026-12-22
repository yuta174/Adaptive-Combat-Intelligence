package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAscensionPrickly;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedAscensionPricklyMixins {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String PROVIDER="Lcom/simplygray/tensuraaddon/skill/PricklyHandsSkill;";
    private static final String TOUCH="onTouchEntity("+M+L+L+D+C+")Z";
    private static final String TICK="applyEffectTick("+L+"I)Z";
    private static final String IFRAMES=L+"invulnerableTime:I";
    private ScopedAscensionPricklyMixins(){}

    @Pseudo @Mixin(targets=ScopedAscensionPrickly.PRICKLY,remap=false)
    abstract static class Provider implements ScopedAscensionPrickly.ProviderWoven {
        @WrapMethod(method=TOUCH)
        private boolean aci$realPricklyTouch(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource raw,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedAscensionPrickly.provider(i,a,t,raw,box,()->stock.call(i,a,t,raw,box));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$onlyRealPricklyBleeding(LivingEntity target,MobEffectInstance effect,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource raw,Changeable<?> box){
            return ScopedAscensionPrickly.install(target,effect,i,a,t,raw,box,()->stock.call(target,effect));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=PROVIDER+"addMasteryPoint("+M+L+")V"))
        private void aci$onlyRealPricklyMastery(@Coerce Object self,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedAscensionPrickly.mastery(i,a))stock.call(self,i,a);
        }
    }

    @Pseudo @Mixin(targets=ScopedAscensionPrickly.BLEED,remap=false)
    abstract static class Bleeding implements ScopedAscensionPrickly.BleedWoven {
        @WrapMethod(method=TICK)
        private boolean aci$exactAuthoredBleedCadence(LivingEntity t,int amp,Operation<Boolean> stock){
            return ScopedAscensionPrickly.tick(t,amp,()->stock.call(t,amp));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/damagesource/DamageSources;source(Lnet/minecraft/resources/ResourceKey;)"+D))
        private DamageSource aci$onlyRealActorlessSource(DamageSources factory,ResourceKey<DamageType> kind,
                Operation<DamageSource> stock,LivingEntity t){
            return ScopedAscensionPrickly.allocate(t,kind.location(),()->stock.call(factory,kind));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target=
            "Lcom/simplygray/tensuraaddon/util/BloodElement;tag("+D+")"+D))
        private DamageSource aci$actualBloodElement(DamageSource source,Operation<DamageSource> stock,LivingEntity t){
            return ScopedAscensionPrickly.tag(t,source,()->stock.call(source));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=IFRAMES))
        private void aci$captureActualOriginalIframeWrite(LivingEntity t,int value,Operation<Void> stock){
            ScopedAscensionPrickly.escrowReset(t,value,()->stock.call(t,value));
        }
        @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
        private boolean aci$onlyExactNativeBleedHurt(LivingEntity t,DamageSource raw,float amount,Operation<Boolean> stock){
            return ScopedAscensionPrickly.hurt(t,raw,amount,()->stock.call(t,raw,amount));
        }
    }

    @Mixin(value=LivingEntity.class,remap=false)
    abstract static class Iframes implements ScopedAscensionPrickly.IframeWoven {
        @WrapOperation(method="hurt("+D+"F)Z",require=1,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target=IFRAMES))
        private int aci$commitExactIframeAfterIncomingAccepts(LivingEntity t,Operation<Integer> stock,DamageSource raw){
            return dev.tensura.aci.ScopedTuskNails.readNativeTimer(t,raw,()->ScopedAscensionPrickly.iframeRead(t,raw,()->dev.tensura.aci.ScopedHatefulShiver.iframe(t,raw,()->stock.call(t))));
        }
    }
}
