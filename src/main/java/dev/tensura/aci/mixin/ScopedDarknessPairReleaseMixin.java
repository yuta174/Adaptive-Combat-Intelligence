package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedDarknessPair;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=ScopedDarknessPair.BASE,remap=false)
abstract class ScopedDarknessPairReleaseMixin implements ScopedDarknessPair.Woven {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$darkBaseDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedDarknessPair.debit(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/ability/magic/dark/AbstractDarknessMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"),require=1)
    private void aci$darkBaseCast(@Coerce Object spell,ServerLevel w,ManasSkillInstance i,LivingEntity a,int m,Operation<Void> stock){
        ScopedDarknessPair.enter(a,i,m,()->stock.call(spell,w,i,a,m));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=
        "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"),require=1)
    private void aci$darkBaseMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(ScopedDarknessPair.mastery(a,i))stock.call(i,a);
    }
}
