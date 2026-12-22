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
@Mixin(targets={GrimoireBursts.TOMB+"ChainDragonLightningMagic",GrimoireBursts.TOMB+"GraspHeartMagic","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$FrostNova","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$DarkMoon","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$FairyGlitter","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$FairyLaw","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Vollzanbel","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$AncientDeathRancor","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$HomingSoulmass","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$StarsOfRuin","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Judradjim","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$ChaosStorm","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Silence","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$AbsoluteZero","com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Zoltraak"},remap=false)
abstract class GrimoireBurstBodyMixin {
    @WrapMethod(method="cast")
    private void aci$burstBody(ServerLevel w,ManasSkillInstance i,LivingEntity caster,int mode,Operation<Void> original){
        GrimoireBursts.body(w,i,caster,mode,()->original.call(w,i,caster,mode));
    }
}
