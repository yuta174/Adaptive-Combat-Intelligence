package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.BlackLightningPress;
import dev.tensura.aci.ScopedAspectualJails;
import dev.tensura.aci.ScopedWindTornado;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraDamageHelper.class,remap=false)
abstract class ScopedLightningDamageMixin {
    @WrapOperation(method="hurtDouble",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
    private static boolean aci$guardBothDamageComponents(Entity target,DamageSource source,float damage,Operation<Boolean> original){
        return dev.tensura.aci.ScopedCompanionDragonForce.late(target,source)&&dev.tensura.aci.ScopedSkyCyclones.write(target,source)&&dev.tensura.aci.ScopedArcaneBeams.write(target,source)&&dev.tensura.aci.ScopedCrushingGravity.writes(target,source)&&dev.tensura.aci.ScopedNightmareBodies.late(target,source)&&dev.tensura.aci.ScopedSlayerHazards.damage(target,source)&&dev.tensura.aci.ScopedSlayerFireBrand.damage(target,source)&&dev.tensura.aci.ScopedExplosionField.damage(target,source)&&dev.tensura.aci.ScopedDevilZerothDefenses.splitWrite(target,source)&&ScopedWindTornado.write(source,target)&&dev.tensura.aci.ScopedBlizzardFields.damage(target,source)&&dev.tensura.aci.ScopedFlameJails.attackWrite(target,source)&&ScopedAspectualJails.attackWrite(target,source)&&dev.tensura.aci.ScopedNativeCleaves.nestedWrite(target,source)&&dev.tensura.aci.ScopedCoreSpikes.source(target,source)&&BlackLightningPress.hurt(target,source,()->original.call(target,source,damage));
    }
    // This branch is reached only after the first native component succeeded. Don't reset its
    // i-frames or attempt the second component if a synchronous callback revoked authority.
    @Inject(method="hurtDouble",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,ordinal=0,
        target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),cancellable=true)
    private static void aci$preserveFirstHit(Entity target,DamageSource first,float amount,DamageSource second,float split,
                                             CallbackInfoReturnable<Boolean> cir){
        if(!dev.tensura.aci.ScopedCompanionDragonForce.late(target,first)||!dev.tensura.aci.ScopedSkyCyclones.write(target,first)||!dev.tensura.aci.ScopedArcaneBeams.write(target,first)||!dev.tensura.aci.ScopedCrushingGravity.writes(target,first)||!dev.tensura.aci.ScopedNightmareBodies.late(target,first)||!dev.tensura.aci.ScopedSlayerHazards.damage(target,first)||!dev.tensura.aci.ScopedSlayerFireBrand.damage(target,first)||!dev.tensura.aci.ScopedExplosionField.damage(target,first)||!dev.tensura.aci.ScopedDevilZerothDefenses.splitWrite(target,first)||!ScopedWindTornado.write(first,target)||!dev.tensura.aci.ScopedBlizzardFields.damage(target,first)||!dev.tensura.aci.ScopedFlameJails.attackWrite(target,first)||!ScopedAspectualJails.attackWrite(target,first)||!dev.tensura.aci.ScopedNativeCleaves.nestedWrite(target,first)||!dev.tensura.aci.ScopedCoreSpikes.source(target,first)||!BlackLightningPress.allowHurt(target,first))cir.setReturnValue(true);
    }
    @Inject(method="hurtDouble",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,ordinal=1,
        target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),cancellable=true,require=1)
    private static void aci$noJailIFrameTailAfterRevocation(Entity target,DamageSource first,float amount,DamageSource second,float split,
                                                            CallbackInfoReturnable<Boolean> cir){
        if(!dev.tensura.aci.ScopedCompanionDragonForce.late(target,first)||!dev.tensura.aci.ScopedSkyCyclones.write(target,first)||!dev.tensura.aci.ScopedArcaneBeams.write(target,first)||!dev.tensura.aci.ScopedCrushingGravity.writes(target,first)||!dev.tensura.aci.ScopedNightmareBodies.late(target,first)||!dev.tensura.aci.ScopedSlayerHazards.damage(target,first)||!dev.tensura.aci.ScopedSlayerFireBrand.damage(target,first)||!dev.tensura.aci.ScopedExplosionField.damage(target,first)||!dev.tensura.aci.ScopedDevilZerothDefenses.splitWrite(target,first)||!ScopedWindTornado.write(first,target)||!dev.tensura.aci.ScopedBlizzardFields.damage(target,first)||!dev.tensura.aci.ScopedFlameJails.attackWrite(target,first)||!ScopedAspectualJails.attackWrite(target,first))cir.setReturnValue(true);
    }
}
