package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedOrpheusStrikes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedOrpheusStrikes.SKILL,remap=false)
public abstract class ScopedOrpheusPressMixin implements ScopedOrpheusStrikes.NativeOwner {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedOrpheusStrikes.enter(a,i,key,mode))cb.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> call){
        return ScopedOrpheusStrikes.pay(a,i,mode,()->call.call(a,i,mode));
    }
    @WrapOperation(method="sonicBlast",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$beam(ServerLevel world,Class<LivingEntity> type,AABB bounds,Predicate<? super LivingEntity> predicate,
                                     Operation<List<LivingEntity>> call,ManasSkillInstance i,LivingEntity a,ServerLevel expected){
        return ScopedOrpheusStrikes.targets(ScopedOrpheusStrikes.SONIC,a,()->call.call(world,type,bounds,predicate));
    }
    @WrapOperation(method="requiem",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/orpheus/OrpheusCore;around(Lnet/minecraft/world/entity/LivingEntity;D)Ljava/util/List;"))
    private List<LivingEntity> aci$around(LivingEntity a,double size,Operation<List<LivingEntity>> call){
        return ScopedOrpheusStrikes.targets(ScopedOrpheusStrikes.REQUIEM,a,()->call.call(a,size));
    }
}
