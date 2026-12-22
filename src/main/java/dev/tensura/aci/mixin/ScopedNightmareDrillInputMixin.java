package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareBodies;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.mojang.datafixers.util.Pair;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

@Pseudo @Mixin(targets=ScopedNightmareBodies.DRILL_TYPE,remap=false)
abstract class ScopedNightmareDrillInputMixin implements ScopedNightmareBodies.Hook {
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int t,int m,Operation<Boolean> stock){
        return ScopedNightmareBodies.heldHook(a,i,t,m,()->stock.call(i,a,t,m));
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int t,int key,int mode,Operation<Void> stock){
        ScopedNightmareBodies.releaseHook(a,i,t,key,mode,()->stock.call(i,a,t,key,mode));
    }

    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
    private MagicCircle aci$neverExtendForeignCircle(float size,int life,MagicCircleVariant variant,LivingEntity a,
        CompoundTag tag,float scale,Vec3 pos,ManasSkillInstance i,int mode,Pair<Double,Double> bill,Operation<MagicCircle> stock){
        return ScopedNightmareBodies.circle(a,i)?stock.call(size,life,variant,a,tag,scale,pos,i,mode,bill):null;
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedNightmareBodies.pay(a,i,mode,0D,0D,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level w,Entity e,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int t,int key,int mode){
        return ScopedNightmareBodies.insert(w,e,a,i,null,mode,null,null,450F,1.5,48,()->stock.call(w,e));
    }
}
