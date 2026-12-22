package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedArcaneHolyHit;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets={
    "com.github.hvnbael.trnightmare.ability.skill.unique.SaintSkill",
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.MetatronSkill",
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.SuryaSkill"},remap=false)
abstract class ScopedMeltContactMixin implements ScopedArcaneHolyHit.Woven {
    @WrapOperation(method="onDamageEntity",require=1,at={
        @At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/SaintSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;)Z"),
        @At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/MetatronSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;)Z"),
        @At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/SuryaSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;)Z")})
    private boolean aci$meltFirstQuery(@Coerce Object skill,LivingEntity actor,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource source,Changeable<Float> amount){
        return ScopedArcaneHolyHit.meltSlot(i,a,foe,source,()->stock.call(skill,actor));
    }
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$meltReset(LivingEntity target,int value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource parent,Changeable<Float> amount){
        if(ScopedArcaneHolyHit.reset(target,value,i,a,parent))stock.call(target,value);
    }
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$meltChild(LivingEntity target,DamageSource d,float amount,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource parent,Changeable<Float> originalAmount){
        return ScopedArcaneHolyHit.holy(target,d,amount,i,a,parent,()->stock.call(target,d,amount));
    }
}
