package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedPlantTrap;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedPlantMixins {
    @Pseudo @Mixin(targets={ScopedPlantTrap.PROVIDER},remap=false)
    abstract static class Provider implements ScopedPlantTrap.Woven {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$plantInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedPlantTrap.enter(this,i,a,slot,mode);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedPlant(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedPlantTrap.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
    @Pseudo @Mixin(targets=ScopedPlantTrap.PROVIDER,remap=false)
    abstract static class Trap {
        @WrapOperation(method="vineTrap",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$vineTarget(LivingEntity a,double range,boolean first,boolean second,Operation<LivingEntity> original){
            return ScopedPlantTrap.pick(a,range,first,second,original.call(a,range,first,second));
        }
        @WrapOperation(method="vineTrap",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$vineSpend(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
            return ScopedPlantTrap.exhausted(a,i,mode,()->original.call(a,i,mode));
        }
    }
}
