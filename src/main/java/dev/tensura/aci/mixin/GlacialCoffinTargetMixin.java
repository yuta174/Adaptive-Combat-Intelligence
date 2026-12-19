package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireCoffin;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$GlacialCoffin",remap=false)
abstract class GlacialCoffinTargetMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$noSelfFallback(LivingEntity actor,double range,boolean mobs,Operation<LivingEntity> stock,
            ServerLevel level,ManasSkillInstance i,LivingEntity caster,int mode){
        return GrimoireCoffin.selected(actor,i,mode,()->stock.call(actor,range,mobs));
    }
}
