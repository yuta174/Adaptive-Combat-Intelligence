package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSlayerHazards;
import dev.tensura.aci.ScopedSlayerFireBrand;
import dev.tensura.aci.ScopedDevilZerothDefenses;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts$Striker",remap=false)
abstract class ScopedSlayerHazardImpactMixin{
    @WrapOperation(method="pulse",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=1)
    private void aci$latePulse(LivingEntity t,int i,Operation<Void> stock){
        if(ScopedSlayerHazards.reset((SlayerArts.Striker)(Object)this,t)&&ScopedDevilZerothDefenses.late((SlayerArts.Striker)(Object)this,t))stock.call(t,i);
    }
    @WrapOperation(method="hit",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
    private boolean aci$lateDirect(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock){
        return ScopedSlayerHazards.damage(t,d)&&ScopedSlayerFireBrand.damage(t,d)&&ScopedDevilZerothDefenses.lateRaw(this,t,d)&&stock.call(t,d,raw);
    }
    @WrapOperation(method="hit",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$scopedIceSwordSplit(Entity t,DamageSource a,DamageSource b,float raw,Operation<Boolean> stock){
        return ScopedDevilZerothDefenses.split(this,t,a,b,()->stock.call(t,a,b,raw));
    }

}
