package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMysticCorroder;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedMysticCorroder.IMPL,remap=false)
abstract class ScopedMysticCorroderMixin implements ScopedMysticCorroder.Woven {
    @WrapMethod(method="onHeld")
    private boolean aci$firstNativeDissolve(ManasSkillInstance i,LivingEntity a,int duration,int mode,Operation<Boolean> stock){
        return ScopedMysticCorroder.held(a,i,duration,mode,()->stock.call(i,a,duration,mode));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$dissolveNativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedMysticCorroder.outOfEnergy(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$nativeOriginalRoster(Level l,Class<T> kind,AABB box,Predicate<? super T> filter,Operation<List<T>> stock,
            ManasSkillInstance i,LivingEntity a,int duration,int mode){
        return ScopedMysticCorroder.roster(a,l,kind,box,filter,p->stock.call(l,kind,box,p));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeOriginalDissolve(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int duration,int mode){
        return ScopedMysticCorroder.hurt(a,t,d,amount,()->stock.call(t,d,amount));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IIZZZLjava/util/UUID;Lio/github/manasmods/tensura/storage/ability/AbilitySlot;)Z"))
    private boolean aci$nativeOriginalStatus(LivingEntity t,Holder<MobEffect> effect,int duration,int amp,boolean ambient,
            boolean particles,boolean icon,UUID source,AbilitySlot slot,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int ticks,int mode){
        return ScopedMysticCorroder.status(a,t,effect,duration,amp,ambient,particles,icon,source,slot,
            ()->stock.call(t,effect,duration,amp,ambient,particles,icon,source,slot));
    }
}
