package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={"com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Vollzanbel"},remap=false)
abstract class GrimoireBurstBurnMixin {
    @WrapOperation(method="lambda$cast$0", at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForTicks(I)V"))
    private static void aci$burstBurn(LivingEntity target,int ticks,Operation<Void> stock){
        if(GrimoireBursts.effect(target))stock.call(target,ticks);
    }
}
