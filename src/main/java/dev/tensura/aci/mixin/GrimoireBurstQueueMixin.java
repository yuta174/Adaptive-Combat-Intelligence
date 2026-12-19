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
@Mixin(targets={GrimoireBursts.TOMB+"GraspHeartMagic","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$DarkMoon","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$FairyGlitter","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$FairyLaw","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Vollzanbel"},remap=false)
abstract class GrimoireBurstQueueMixin {
    @WrapOperation(method="cast", at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;schedule(ILjava/lang/Runnable;)V"))
    private void aci$burstQueue(int delay,Runnable work,Operation<Void> stock){
        GrimoireBursts.schedule(delay,work,(ticks,task)->stock.call(ticks,task));
    }
}
