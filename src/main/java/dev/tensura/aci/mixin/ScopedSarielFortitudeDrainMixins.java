package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSarielFortitudeDrain;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedSarielFortitudeDrainMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Melee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$actualFortitudeOrigin(Entity t,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedSarielFortitudeDrain.actualMelee((Entity)(Object)this,t,source,raw,()->stock.call(t,source,raw));
        }
    }
    @Pseudo @Mixin(targets=ScopedSarielFortitudeDrain.IMPL,remap=false)
    static abstract class Skill {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$deferNativeFortitude(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                                                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedSarielFortitudeDrain.request(i,a,t,d,box,()->stock.call(i,a,t,d,box));
        }
        @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/SarielSkill;fortitudeDrain(FLnet/minecraft/world/entity/LivingEntity;)F"))
        private float aci$exactStockRatio(float r,LivingEntity t,Operation<Float> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedSarielFortitudeDrain.nativeDrain(r,t,i,a,()->stock.call(r,t));
        }
        @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
        private void aci$actualHealthDrain(LivingEntity t,float after,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedSarielFortitudeDrain.physical(t,after,i,a,()->stock.call(t,after));
        }
        @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;F)Z"))
        private boolean aci$actualSpiritDrain(LivingEntity t,Entity actor,float amount,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedSarielFortitudeDrain.spiritual(t,actor,amount,i,()->stock.call(t,actor,amount));
        }
        @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
            target="Lio/github/hvnbael/legacytensura/capability/ep/TensuraEPCapability;sync(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$actualVictimSync(LivingEntity t,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedSarielFortitudeDrain.nativeSync(t,i,a,()->stock.call(t));
        }
        @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
        private void aci$actualFortitudeCooldown(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock,ManasSkillInstance input,LivingEntity a){
            ScopedSarielFortitudeDrain.cooldown(i,seconds,mode,a,()->stock.call(i,seconds,mode));
        }
        @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$genuineFortitudeMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedSarielFortitudeDrain.mastery(i,a))stock.call(i,a);
        }
    }
    private ScopedSarielFortitudeDrainMixins(){}
}
