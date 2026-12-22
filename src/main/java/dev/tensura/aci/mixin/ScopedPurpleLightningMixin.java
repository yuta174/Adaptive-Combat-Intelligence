package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedCoreThunder;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.simplygray.tensuraaddon.skill.PurpleLightningSkill",remap=false)
abstract class ScopedPurpleLightningMixin implements ScopedCoreThunder.Woven {
    @WrapMethod(method="onPressed")
    private void aci$nativeAim(ManasSkillInstance i,LivingEntity a,int k,int mode,Operation<Void> origin){
        ScopedCoreThunder.nativePress(a,i,k,mode,()->origin.call(i,a,k,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$retainOriginal(LivingEntity a,double range,boolean x,boolean y,Operation<LivingEntity> origin){
        return ScopedCoreThunder.pick(a,range,x,y,()->origin.call(a,range,x,y));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILnet/minecraft/world/phys/Vec3;Lio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)V"))
    private void aci$noUnleasedCircle(float radius,int life,Vec3 pos,MagicCircleVariant variant,LivingEntity a,CompoundTag n,ManasSkillInstance i,int mode,Pair<?,?> cost,Operation<Void> origin){
        if(ScopedCoreThunder.drawCircle(a,i))origin.call(radius,life,pos,variant,a,n,i,mode,cost);
    }
    @WrapMethod(method="onRelease")
    private void aci$nativeRelease(ManasSkillInstance i,LivingEntity a,int ticks,int k,int mode,Operation<Void> origin){
        ScopedCoreThunder.nativeRelease(a,i,ticks,k,mode,()->origin.call(i,a,ticks,k,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> origin){
        return ScopedCoreThunder.payment(a,i,mode,()->origin.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level level,Entity e,Operation<Boolean> origin,ManasSkillInstance i,LivingEntity a,int ticks,int k,int mode){
        return ScopedCoreThunder.insert(level,e,a,i,mode,()->origin.call(level,e));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lcom/simplygray/tensuraaddon/entity/PurpleStrikeEntity;spawn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;FZ)V"))
    private void aci$boundSidecar(Level level,Vec3 at,float radius,boolean mastered,Operation<Void> origin,
                                  ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        if(ScopedCoreThunder.purpleVisual(level,at,radius,mastered,a,i))origin.call(level,at,radius,mastered);
    }
}
