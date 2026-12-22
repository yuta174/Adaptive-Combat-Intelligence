package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.WingedCatBlink;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.space.TeleportMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TeleportMagic.class,remap=false)
abstract class WingedCatTeleportMixin{
    @WrapMethod(method="onRelease")
    private void aci$cast(ManasSkillInstance i,LivingEntity a,int duration,int key,int mode,Operation<Void> op){
        if(WingedCatBlink.claim(i,a,mode))try{op.call(i,a,duration,key,mode);}catch(WingedCatBlink.Declined stop){if(!WingedCatBlink.scoped())throw stop;}
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$ground(Level l,Entity a,ClipContext.Fluid fluid,double range,Operation<BlockHitResult> op){
        return WingedCatBlink.hit(a,op.call(l,a,fluid,range));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/magic/spiritual/space/TeleportMagic;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;DD)Z"))
    private boolean aci$cost(TeleportMagic spell,LivingEntity a,ManasSkillInstance i,double aura,double mp,Operation<Boolean> op){
        return !WingedCatBlink.mayDebit(a,i,aura,mp)||op.call(spell,a,i,aura,mp);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/subclass/ISpatialMovement;warp(Lnet/minecraft/world/entity/LivingEntity;DDD)V"))
    private void aci$warp(LivingEntity a,double x,double y,double z,Operation<Void> op){
        if(!WingedCatBlink.nativeWarp(a,x,y,z))throw new WingedCatBlink.Declined();
        op.call(a,x,y,z);
        if(WingedCatBlink.scoped())WingedCatBlink.moved(a);
    }
}
