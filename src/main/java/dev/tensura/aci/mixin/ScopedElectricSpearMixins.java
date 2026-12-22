package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedElectricSpear;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedElectricSpearMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        S="Lio/github/manasmods/tensura/ability/skill/Skill;",
        CORE="Lcom/github/hvnbael/trnightmare/ability/skill/unique/electromaster/ElectromasterCombat;",
        SPEAR="spear("+S+I+L+")V";

    @Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.skill.unique.ElectromasterSkill",
        "com.github.hvnbael.trnightmare.ability.skill.ultimate.RailgunLevel5Skill"},remap=false)
    abstract static class Input implements ScopedElectricSpear.Woven {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=CORE+SPEAR))
        private void aci$nativeSpear(Skill skill,ManasSkillInstance i,LivingEntity a,Operation<Void> stock,
                                    ManasSkillInstance original,LivingEntity actor,int key,int mode){
            ScopedElectricSpear.enter(skill,original,actor,key,mode,i,a);
            stock.call(skill,i,a);
        }
    }

    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.electromaster.ElectromasterCombat",remap=false)
    abstract static class Contact {
        @WrapOperation(method=SPEAR,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
        private static boolean aci$nativeFee(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
            return ScopedElectricSpear.fee(a,aura,mp,()->stock.call(a,aura,mp));
        }
        @WrapOperation(method=SPEAR,require=2,at=@At(value="INVOKE",target=CORE+"zap("+S+I+L+L+"FI)V"))
        private static void aci$guardBothStrikeSites(Skill skill,ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                                                    float damage,int mode,Operation<Void> stock){
            ScopedElectricSpear.zap(skill,i,a,victim,damage,mode,()->stock.call(skill,i,a,victim,damage,mode));
        }
    }
}
