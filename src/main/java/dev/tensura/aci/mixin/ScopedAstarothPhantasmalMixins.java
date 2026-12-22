package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAstarothPhantasmal;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedAstarothPhantasmalMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Melee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$actualPhantasmalOrigin(Entity t,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedAstarothPhantasmal.actualMelee((Entity)(Object)this,t,source,raw,()->stock.call(t,source,raw));
        }
    }
    @Pseudo @Mixin(targets=ScopedAstarothPhantasmal.IMPL,remap=false)
    static abstract class Skill {
        private static final String SPIRIT="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)Z";
        @WrapMethod(method="onDamageEntity")
        private boolean aci$deferNativePhantasmal(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                                                  Changeable<Float> box,Operation<Boolean> stock){
            return ScopedAstarothPhantasmal.request(i,a,t,d,box,()->stock.call(i,a,t,d,box));
        }
        @WrapOperation(method="applyPhantasmal",require=1,at=@At(value="INVOKE",target=SPIRIT,ordinal=0))
        private boolean aci$actualPhantasmalPercent(LivingEntity t,Entity a,DamageSource d,float n,Operation<Boolean> stock,
                                                   ManasSkillInstance i){
            return ScopedAstarothPhantasmal.spiritual(0,t,a,d,n,i,()->stock.call(t,a,d,n));
        }
        @WrapOperation(method="applyPhantasmal",require=1,at=@At(value="INVOKE",target=SPIRIT,ordinal=1))
        private boolean aci$actualDrowsinessBonus(LivingEntity t,Entity a,DamageSource d,float n,Operation<Boolean> stock,
                                                  ManasSkillInstance i){
            return ScopedAstarothPhantasmal.spiritual(1,t,a,d,n,i,()->stock.call(t,a,d,n));
        }
        @WrapOperation(method="applyPhantasmal",require=2,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
        private MobEffectInstance aci$doNotBorrowOtherExactPhantasmalStatus(LivingEntity t,Holder<MobEffect> kind,Operation<MobEffectInstance> stock){
            return ScopedAstarothPhantasmal.readDrowsiness(t,stock.call(t,kind));
        }
        @WrapOperation(method="applyPhantasmal",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$actualAttributedDrowsiness(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill sk,int m,Operation<Boolean> stock){
            return ScopedAstarothPhantasmal.producer(t,e,a,sk,m,()->stock.call(t,e,a,sk,m));
        }
    }
    private ScopedAstarothPhantasmalMixins(){}
}
