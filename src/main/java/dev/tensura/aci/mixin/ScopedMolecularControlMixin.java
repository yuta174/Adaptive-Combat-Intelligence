package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedMolecularControl;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets=ScopedMolecularControl.TYPE,remap=false)
abstract class ScopedMolecularControlMixin implements ScopedMolecularControl.Hook {
    @WrapMethod(method="onPressed")
    private void aci$entityPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        ScopedMolecularControl.press(i,a,key,mode,()->stock.call(i,a,key,mode));
    }
    @WrapMethod(method="onHeld")
    private boolean aci$entityHold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
        return ScopedMolecularControl.held(i,a,ticks,mode,()->stock.call(i,a,ticks,mode));
    }
    @WrapMethod(method="onRelease")
    private void aci$entityRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        ScopedMolecularControl.release(i,a,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
    }
    @WrapOperation(method={"onPressed","onHeld","onRelease"},require=3,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$nativeTransientRange(ManasSkillInstance skill,Operation<CompoundTag> stock){
        return ScopedMolecularControl.tag(skill,()->stock.call(skill));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DDZZZ)Lnet/minecraft/world/entity/Entity;"))
    private Entity aci$nativeTarget(LivingEntity a,double reach,double margin,boolean x,boolean y,boolean z,Operation<Entity> stock){
        return ScopedMolecularControl.target(a,reach,margin,x,y,z,()->stock.call(a,reach,margin,x,y,z));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/event/TensuraEntityEvents$ForceMovementEvent;move(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/manascore/network/api/util/Changeable;)Ldev/architectury/event/EventResult;"))
    private EventResult aci$veto(TensuraEntityEvents.ForceMovementEvent hook,Entity t,Entity a,ManasSkillInstance i,Changeable<Vec3> v,Operation<EventResult> stock){
        return ScopedMolecularControl.movement(t,a,i,v,()->stock.call(hook,t,a,i,v));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$motion(Entity t,Vec3 v,Operation<Void> stock){
        ScopedMolecularControl.velocity(t,v,()->stock.call(t,v));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;resetFallDistance()V"))
    private void aci$fall(Entity t,Operation<Void> stock){
        ScopedMolecularControl.fall(t,()->stock.call(t));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;hurtMarked:Z"))
    private void aci$motionSync(Entity t,boolean v,Operation<Void> stock){
        ScopedMolecularControl.mark(t,v,()->stock.call(t,v));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;markDirty()V"))
    private void aci$privateRelease(ManasSkillInstance i,Operation<Void> stock){
        ScopedMolecularControl.dirty(i,()->stock.call(i));
    }
}
