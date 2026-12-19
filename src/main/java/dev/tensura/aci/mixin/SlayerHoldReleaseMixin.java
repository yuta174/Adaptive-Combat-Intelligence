package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SlayerHolds;
import dev.tensura.aci.ScopedGoldDevilCharge;
import dev.tensura.aci.ScopedGravityGodOrbit;
import dev.tensura.aci.ScopedGravitySingularity;
import dev.tensura.aci.SlayerRushes;
import dev.tensura.aci.SlayerSlams;
import dev.tensura.aci.SlayerLines;
import dev.tensura.aci.SlayerBursts;
import dev.tensura.aci.SlayerZones;
import dev.tensura.aci.SchoolShots;
import dev.tensura.aci.SchoolZones;
import dev.tensura.aci.SlayerCoatings;
import dev.tensura.aci.SlayerSteps;
import dev.tensura.aci.SlayerGravityCones;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic",remap=false)
abstract class SlayerHoldReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$oneHold(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> nativeRelease){
        if(!ScopedGoldDevilCharge.enterRelease(a,i,ticks,key,mode))return;
        if(ScopedGravityGodOrbit.scoped(a)){ScopedGravityGodOrbit.enter(a,i,ticks,key,mode,()->nativeRelease.call(i,a,ticks,key,mode));return;}
        if(ScopedGravitySingularity.scoped(a)){ScopedGravitySingularity.enter(a,i,ticks,key,mode,()->nativeRelease.call(i,a,ticks,key,mode));return;}
        SchoolShots.enter(a,i,mode,()->SchoolZones.enter(a,i,mode,()->SlayerGravityCones.enter(a,i,mode,()->SlayerSteps.enter(a,i,mode,()->SlayerCoatings.enter(a,i,mode,()->SlayerZones.enter(a,i,mode,()->SlayerBursts.enter(a,i,mode,()->SlayerLines.enter(a,i,mode,()->SlayerSlams.enter(a,i,mode,()->SlayerRushes.enter(a,i,mode,()->SlayerHolds.enter(a,i,mode,()->nativeRelease.call(i,a,ticks,key,mode))))))))))));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        if(ScopedGravityGodOrbit.scoped(a))return ScopedGravityGodOrbit.debit(a,i,mode,()->stock.call(a,i,mode));
        if(ScopedGravitySingularity.scoped(a))return ScopedGravitySingularity.debit(a,i,mode,()->stock.call(a,i,mode));
        return SchoolShots.debit(a,i,mode,()->SchoolZones.debit(a,i,mode,()->SlayerGravityCones.debit(a,i,mode,()->SlayerSteps.debit(a,i,mode,()->SlayerCoatings.debit(a,i,mode,()->SlayerZones.debit(a,i,mode,()->SlayerBursts.debit(a,i,mode,()->SlayerLines.debit(a,i,mode,()->SlayerSlams.debit(a,i,mode,()->SlayerRushes.debit(a,i,mode,()->SlayerHolds.debit(a,i,mode,()->stock.call(a,i,mode))))))))))));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/ArcaneSlayerSpellMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;)Z"))
    private boolean aci$execute(ArcaneSlayerSpellMagic m,ServerLevel l,SlayerArts.Striker k,Operation<Boolean> stock){
        if(ScopedGravityGodOrbit.scoped(k.caster()))return ScopedGravityGodOrbit.cast(k,()->stock.call(m,l,k));
        if(ScopedGravitySingularity.scoped(k.caster()))return ScopedGravitySingularity.cast(k,()->stock.call(m,l,k));
        return SchoolShots.cast(k,()->SchoolZones.cast(k,()->SlayerGravityCones.cast(k,()->SlayerSteps.cast(k,()->SlayerCoatings.cast(k,()->SlayerZones.cast(k,()->SlayerBursts.cast(k,()->SlayerLines.cast(k,()->SlayerSlams.cast(k,()->SlayerRushes.cast(k,()->SlayerHolds.cast(k,()->stock.call(m,l,k))))))))))));
    }
}
