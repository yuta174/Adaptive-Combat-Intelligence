package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreSpikes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.ice.IcicleSpearMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=IcicleSpearMagic.class,remap=false)
abstract class ScopedIcicleSpearMixin {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedCoreSpikes.claim(a,i,0,key,mode,false))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int hold,int key,int mode,Operation<Void> original){
        if(ScopedCoreSpikes.claim(a,i,hold,key,mode,true))original.call(i,a,hold,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$target(LivingEntity a,double range,boolean x,boolean y,Operation<LivingEntity> op){
        return ScopedCoreSpikes.select(a,range,x,y,op.call(a,range,x,y));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> op){
        return ScopedCoreSpikes.payment(a,i,m,()->op.call(a,i,m));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$main(Level w,Entity e,Operation<Boolean> op,ManasSkillInstance i,LivingEntity a,int hold,int key,int mode){
        return ScopedCoreSpikes.spawn(w,e,a,i,()->op.call(w,e));
    }
    @WrapOperation(method="spawnSmallSpikes",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$ring(Level w,Entity e,Operation<Boolean> op,ManasSkillInstance i,LivingEntity a,int mode,Vec3 point,float radius){
        return ScopedCoreSpikes.spawn(w,e,a,i,()->op.call(w,e));
    }
}
