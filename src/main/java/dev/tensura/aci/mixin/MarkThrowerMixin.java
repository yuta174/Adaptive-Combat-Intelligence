package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.architectury.event.EventResult;
import dev.tensura.aci.MarkThrower;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.ThrowerSkill;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ThrowerSkill.class,remap=false)
abstract class MarkThrowerMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claimInput(ManasSkillInstance i,LivingEntity actor,int key,int mode,CallbackInfo c){
        if(!MarkThrower.claim(actor,i,key,mode))c.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$oneCharge(LivingEntity actor,ManasSkillInstance i,int mode,Operation<Boolean> nativeDebit){
        return MarkThrower.debit(actor,i,mode,()->nativeDebit.call(actor,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$onlyOriginalFoe(LivingEntity actor,double range,boolean fluids,Operation<LivingEntity> select){
        return MarkThrower.pick(actor,range,fluids,()->select.call(actor,range,fluids));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/event/TensuraEntityEvents$ForceMovementEvent;move(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/manascore/network/api/util/Changeable;)Ldev/architectury/event/EventResult;"))
    private EventResult aci$nativePolicy(TensuraEntityEvents.ForceMovementEvent hooks,Entity target,Entity caster,
            ManasSkillInstance i,Changeable<Vec3> request,Operation<EventResult> nativePolicy){
        return MarkThrower.move(target,caster,i,request,()->nativePolicy.call(hooks,target,caster,i,request));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
      "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$exactImpulse(LivingEntity foe,Vec3 v,Operation<Void> nativeWrite,
            ManasSkillInstance i,LivingEntity actor,int key,int mode){
        if(MarkThrower.impulseAllowed(foe,v,actor))nativeWrite.call(foe,v);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/ability/skill/unique/ThrowerSkill;getProjectile(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Lnet/minecraft/world/entity/projectile/Projectile;"))
    private Projectile aci$noItemBranch(Level l,LivingEntity a,ItemStack held,ManasSkillInstance i,Operation<Projectile> vanilla){
        MarkThrower.forbidItemBranch(a);
        return vanilla.call(l,a,held,i);
    }
}
