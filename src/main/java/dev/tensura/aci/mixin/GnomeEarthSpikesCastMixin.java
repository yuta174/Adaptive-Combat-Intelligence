package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GnomeEarthSpikes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthSpikesMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=EarthSpikesMagic.class,remap=false)
abstract class GnomeEarthSpikesCastMixin {
    @WrapMethod(method="onRelease")
    private void aci$scope(ManasSkillInstance i,LivingEntity actor,int duration,int slot,int mode,Operation<Void> op){
        if(GnomeEarthSpikes.claim(i,actor,mode))try{op.call(i,actor,duration,slot,mode);}catch(GnomeEarthSpikes.Declined stop){if(!GnomeEarthSpikes.scoped())throw stop;}
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$beforeDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> op){
        return !GnomeEarthSpikes.mayDebit(a,i,m)||op.call(a,i,m);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$originalOpponent(LivingEntity a,double range,boolean b,boolean c,Operation<LivingEntity> op){
        return GnomeEarthSpikes.selector(op.call(a,range,b,c));
    }
    @WrapOperation(method="spawnSpike",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$oneSpike(Level l,Entity spike,Operation<Boolean> op){return GnomeEarthSpikes.spawn(l,spike,()->op.call(l,spike));}
}
