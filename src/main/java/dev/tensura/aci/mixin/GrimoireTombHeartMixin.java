package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=GrimoireBursts.TOMB+"GraspHeartMagic",remap=false)
public abstract class GrimoireTombHeartMixin {
    @WrapOperation(method="crush",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$crushOnlyOriginal(LivingEntity t,DamageSource source,float n,Operation<Void> stock){
        GrimoireBursts.tombStrike(t,source,n,()->stock.call(t,source,n));
    }
    @WrapOperation(method="crush",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;execute(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private static void aci$originalExecute(LivingEntity t,DamageSource source,Operation<Void> stock){
        GrimoireBursts.tombExecute(t,source,()->stock.call(t,source));
    }
    @WrapOperation(method="crush",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$originalParalyze(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
        return GrimoireBursts.tombHeartStatus(t,e,a)&&stock.call(t,e,a);
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;onDeathSpell(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$preserveExternalArmedGoal(ServerLevel w,LivingEntity a,Vec3 at,Operation<Void> stock){
        if(GrimoireBursts.tombArm(a))stock.call(w,a,at);
    }
}
