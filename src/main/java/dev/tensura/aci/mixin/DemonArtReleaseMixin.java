package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.demon.DemonArt;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DemonChannels;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.demon.DemonArtMagic",remap=false)
abstract class DemonArtReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$scopedEntry(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> orig){
        DemonChannels.enter(a,i,mode,()->orig.call(i,a,ticks,key,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity actor,ManasSkillInstance i,int mode,Operation<Boolean> orig){
        return DemonChannels.debit(actor,i,mode,()->orig.call(actor,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/demon/DemonArts;perform(Lcom/github/hvnbael/trnightmare/ability/magic/demon/DemonArt;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$deferToNative(DemonArt art,ServerLevel l,LivingEntity a,ManasSkillInstance i,Operation<Boolean> orig){
        return DemonChannels.perform(art,a,i,()->orig.call(art,l,a,i));
    }
}
