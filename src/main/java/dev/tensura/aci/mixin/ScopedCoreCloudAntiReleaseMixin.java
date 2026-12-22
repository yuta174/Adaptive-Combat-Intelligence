package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedCoreClouds.ANTIMAGIC,ScopedCoreClouds.ANTISHOCK},remap=false)
abstract class ScopedCoreCloudAntiReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$commit(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,Operation<Void> original){
        if(ScopedCoreClouds.entry(a,i,held,key,mode))original.call(i,a,held,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeBody(Level w,Entity body,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int held,int key,int mode){
        return ScopedCoreClouds.antiWeave(body,w,a,i,()->original.call(w,body));
    }
}
