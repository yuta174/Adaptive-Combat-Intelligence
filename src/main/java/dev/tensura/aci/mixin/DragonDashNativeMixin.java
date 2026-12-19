package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonDashMagic;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.DragonDashes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonDashMagic",remap=false)
abstract class DragonDashNativeMixin {
    @WrapMethod(method="onRelease")
    private void aci$scopedEntry(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> orig){
        DragonDashes.enter(a,i,mode,()->orig.call(i,a,ticks,key,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity actor,ManasSkillInstance i,int mode,Operation<Boolean> orig){
        return DragonDashes.energy(actor,i,mode,()->orig.call(actor,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonDashMagic;dash(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$guardNativeDash(DragonDashMagic spell,ServerLevel l,ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> orig){
        DragonDashes.perform(a,i,mode,()->orig.call(spell,l,i,a,mode));
    }
    @ModifyExpressionValue(method="dash",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;dashEnd(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$nativeEnd(Vec3 end,@Local(argsOnly=true) LivingEntity actor){
        return DragonDashes.endpoint(actor,end);
    }
    @ModifyExpressionValue(method="dash",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private List<LivingEntity> aci$nativeRecipients(List<LivingEntity> values,@Local(argsOnly=true) LivingEntity actor){
        return DragonDashes.recipients(actor,values);
    }
    @WrapOperation(method="dash",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private boolean aci$oneStrike(DragonSlayerKit.Striker s,LivingEntity t,float damage,Operation<Boolean> orig,@Local(argsOnly=true) LivingEntity actor){
        return DragonDashes.strike(actor,t,()->orig.call(s,t,damage));
    }
    @WrapOperation(method="dash",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$effect(LivingEntity t,MobEffectInstance effect,Operation<Boolean> orig,@Local(argsOnly=true) LivingEntity actor){
        return DragonDashes.allowAfterHit(actor,t)&&orig.call(t,effect);
    }
    @WrapOperation(method="dash",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private void aci$push(LivingEntity t,Vec3 dir,double power,Operation<Void> orig,@Local(argsOnly=true) LivingEntity actor){
        if(DragonDashes.allowAfterHit(actor,t))orig.call(t,dir,power);
    }
    @WrapOperation(method="dash",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$commitVerifiedTeleport(LivingEntity a,double x,double y,double z,Operation<Void> orig){
        DragonDashes.move(a,x,y,z,()->orig.call(a,x,y,z));
    }
}
