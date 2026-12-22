package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCoreClouds.DUST_SKILL,remap=false)
abstract class ScopedTrAddonCrystalDustPressMixin implements ScopedCoreClouds.DustHook {
    @WrapMethod(method="onPressed")
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedCoreClouds.dustEntry(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$pick(Level w,Entity a,ClipContext.Fluid f,double r,Operation<BlockHitResult> original){
        return ScopedCoreClouds.dustPick(w,a,r,f,original.call(w,a,f,r));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$body(Level w,Entity body,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int k,int m){
        return ScopedCoreClouds.dustSpawn(body,w,a,i,()->original.call(w,body));
    }
}
