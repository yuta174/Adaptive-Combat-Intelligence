package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedProjection;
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

public final class ScopedProjectionMixins {
    @Pseudo @Mixin(targets=ScopedProjection.PROVIDER,remap=false)
    abstract static class Provider implements ScopedProjection.Woven {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$projectionInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedProjection.enter(this,i,a,slot,mode);
        }
        @WrapOperation(method={"performBarrage","performSpeedBlitz"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ProjectionSorcerySkill;findPrimaryTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"),require=2)
        private LivingEntity aci$projectionFoe(LivingEntity a,double reach,Operation<LivingEntity> stock){
            return ScopedProjection.pick(a,reach,stock.call(a,reach));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedProjection(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedProjection.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
}
