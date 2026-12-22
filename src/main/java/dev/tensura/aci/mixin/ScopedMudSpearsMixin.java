package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreSpikes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.MudSpearsMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=MudSpearsMagic.class,remap=false)
abstract class ScopedMudSpearsMixin {
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int hold,int key,int mode,Operation<Void> original){
        if(ScopedCoreSpikes.claim(a,i,hold,key,mode,true))original.call(i,a,hold,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$target(LivingEntity a,double range,boolean x,boolean y,Operation<LivingEntity> op){
        return ScopedCoreSpikes.select(a,range,x,y,op.call(a,range,x,y));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/magic/aspectual/earth/MudSpearsMagic;isMudHandActive(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$noMudHand(MudSpearsMagic spell,LivingEntity a,Operation<Boolean> op){
        return ScopedCoreSpikes.allowMudHand(a,op.call(spell,a));
    }
    @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> op){
        return ScopedCoreSpikes.payment(a,i,m,()->op.call(a,i,m));
    }
    @WrapOperation(method="spawnSpikesTowardTarget",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$line(Level w,Entity e,Operation<Boolean> op,Entity target,LivingEntity a,ManasSkillInstance i,TensuraSkill skill,int mode,float damage){
        return ScopedCoreSpikes.spawn(w,e,a,i,()->op.call(w,e));
    }
}
