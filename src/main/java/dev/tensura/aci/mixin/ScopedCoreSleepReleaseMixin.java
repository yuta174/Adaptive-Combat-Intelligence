package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.water.SleepMistMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=SleepMistMagic.class,remap=false)
abstract class ScopedCoreSleepReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,Operation<Void> original){
        if(ScopedCoreClouds.entry(a,i,held,key,mode))original.call(i,a,held,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedCoreClouds.sleepPayment(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$body(Level w,Entity e,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int held,int key,int mode){
        return ScopedCoreClouds.weave(e,w,a,i,()->original.call(w,e));
    }
}
