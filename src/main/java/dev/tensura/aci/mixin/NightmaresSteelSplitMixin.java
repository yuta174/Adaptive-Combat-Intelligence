package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresQueuedFields;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedMerlinPress;
import dev.tensura.aci.ScopedTennoPress;
import dev.tensura.aci.ScopedChantedSteel;
import dev.tensura.aci.ScopedLumin;
import dev.tensura.aci.ScopedPaper;
import dev.tensura.aci.ScopedTime;
import dev.tensura.aci.ScopedPoisonSweeps;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraDamageHelper.class,remap=false)
public abstract class NightmaresSteelSplitMixin {
    // On native first-hit success, stop before changing vanilla's invulnerability state for the second hit.
    @Inject(method="hurtDouble",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I",opcode=Opcodes.GETFIELD),cancellable=true)
    private static void aci$afterSuccess(Entity target,DamageSource second,float secondDamage,DamageSource first,
                                         float firstDamage,CallbackInfoReturnable<Boolean> cir){
        if(!dev.tensura.aci.ScopedIceEagles.splitNext(target,first,second)||!dev.tensura.aci.ScopedLegacyIceDragon.splitNext(target,first,second)||!dev.tensura.aci.ScopedWoodFields.splitNext(target,first,second)||!dev.tensura.aci.ScopedFireWalls.splitNext(target,first,second)||!dev.tensura.aci.ScopedCutShots.splitNext(target,first,second)||!NightmaresQueuedFields.allowSplitFollowup(target,first,second)||!dev.tensura.aci.ScopedLavaAssault.splitWrite(target,first,second)||!ScopedChantedSteel.splitFollowup(target,first,second)||!ScopedLumin.splitFollowup(target,first,second)||!ScopedPaper.splitFollowup(target,first,second)||!ScopedTime.splitNext(target,first,second)||!ScopedPoisonSweeps.splitNext(target,first,second)||!GrimoireBursts.gravitySplitNext(target,first,second)||!ScopedMerlinPress.splitNext(target,first,second)||!ScopedTennoPress.splitNext(target,first,second)||!GrimoireBursts.stellarNext(target,first,second)||!dev.tensura.aci.ScopedPiercingBlood.splitNext(target,first,second)||!dev.tensura.aci.ScopedBloodTechniques.splitNext(target,first,second)||!dev.tensura.aci.ScopedCrimsonThorns.splitNext(target,first,second))cir.setReturnValue(true);
    }
    // Native first-hit failure can jump directly to the alternative second-hit site.
    @WrapOperation(method="hurtDouble",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",ordinal=2))
    private static boolean aci$afterFailure(Entity target,DamageSource actual,float amount,Operation<Boolean> call,
                                           Entity victim,DamageSource second,float secondDamage,DamageSource first,float firstDamage){
        return dev.tensura.aci.ScopedIceEagles.splitNext(target,first,second)&&dev.tensura.aci.ScopedLegacyIceDragon.splitNext(target,first,second)&&dev.tensura.aci.ScopedWoodFields.splitNext(target,first,second)&&dev.tensura.aci.ScopedFireWalls.splitNext(target,first,second)&&dev.tensura.aci.ScopedCutShots.splitNext(target,first,second)&&NightmaresQueuedFields.allowSplitFollowup(target,first,second)&&dev.tensura.aci.ScopedLavaAssault.splitWrite(target,first,second)&&ScopedChantedSteel.splitFollowup(target,first,second)&&ScopedLumin.splitFollowup(target,first,second)&&ScopedPaper.splitFollowup(target,first,second)&&ScopedTime.splitNext(target,first,second)&&ScopedPoisonSweeps.splitNext(target,first,second)&&GrimoireBursts.gravitySplitNext(target,first,second)&&ScopedMerlinPress.splitNext(target,first,second)&&ScopedTennoPress.splitNext(target,first,second)&&GrimoireBursts.stellarNext(target,first,second)&&dev.tensura.aci.ScopedPiercingBlood.splitNext(target,first,second)&&dev.tensura.aci.ScopedBloodTechniques.splitNext(target,first,second)&&dev.tensura.aci.ScopedCrimsonThorns.splitNext(target,first,second)&&call.call(target,actual,amount);
    }

    // Starlight calls hurtSplit, not hurtDouble; the pinned methods are distinct.
    @Inject(method="hurtSplit",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I",opcode=Opcodes.GETFIELD),cancellable=true)
    private static void aci$afterStarlightSplitFirst(Entity target,DamageSource first,float fraction,DamageSource second,
                                                    float total,CallbackInfoReturnable<Boolean> cir){
        if(!dev.tensura.aci.StarlightCones.splitNext(target,first,second))cir.setReturnValue(true);
    }

    @WrapOperation(method="hurtSplit",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$starlightSplitWrite(Entity target,DamageSource actual,float amount,Operation<Boolean> original,
                                                  Entity victim,DamageSource first,float fraction,DamageSource second,float total){
        return dev.tensura.aci.StarlightCones.splitNext(target,first,second)&&original.call(target,actual,amount);
    }
}
