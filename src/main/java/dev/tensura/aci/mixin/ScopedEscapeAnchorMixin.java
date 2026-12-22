package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedEscapeAnchor;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets=ScopedEscapeAnchor.IMPL,remap=false)
abstract class ScopedEscapeAnchorMixin implements ScopedEscapeAnchor.Hook {
    @WrapMethod(method="onRelease")
    private void aci$claimEscape(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        ScopedEscapeAnchor.nativeRelease(i,a,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
    }
    @WrapOperation(method={"onRelease","getCastingTime(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;IZ)I"},require=2,
        at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$privateAnchorState(ManasSkillInstance i,Operation<CompoundTag> original){
        return ScopedEscapeAnchor.nativeData(i,()->original.call(i));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedEscapeAnchor.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
    private MagicCircle aci$bindNativeAnchor(float size,int life,MagicCircleVariant variant,boolean spin,LivingEntity a,
                                              CompoundTag n,float look,Vec3 delta,ManasSkillInstance i,int mode,Pair<Double,Double> cost,Operation<MagicCircle> stock){
        return ScopedEscapeAnchor.visual(a,i,n,variant,spin,mode,size,look,delta,cost,life,()->stock.call(size,life,variant,spin,a,n,look,delta,i,mode,cost));
    }
    @WrapOperation(method="onRelease",require=3,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"))
    private Object aci$afterTransmission(Changeable<?> point,Operation<Object> original,ManasSkillInstance i,LivingEntity a){
        return ScopedEscapeAnchor.destination(original.call(point),a);
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$returnOnly(LivingEntity a,double x,double y,double z,Operation<Void> original){
        ScopedEscapeAnchor.move(a,x,y,z,()->original.call(a,x,y,z));
    }
}
