package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBattlewillStrikes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedBattlewillStrikes.BARRAGE_CLASS,remap=false)
public abstract class ScopedNightmareStrikeBarrageMixin implements ScopedBattlewillStrikes.Woven {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        if(ScopedBattlewillStrikes.enter(ScopedBattlewillStrikes.BARRAGE,a,i,key,mode))
            ScopedBattlewillStrikes.boundary(()->stock.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedBattlewillStrikes.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$frames(LivingEntity t,int value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,int key,int mode){
        ScopedBattlewillStrikes.frames(a,t,value,()->stock.call(t,value));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity t,DamageSource source,float amount,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedBattlewillStrikes.hit(a,t,source,amount,()->stock.call(t,source,amount));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/battlewill/BattlewillHelper;getTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$ray(LivingEntity a,double range,Operation<LivingEntity> stock){
        return ScopedBattlewillStrikes.ray(a,range,()->stock.call(a,range));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$move(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedBattlewillStrikes.move(a,x,y,z,()->stock.call(a,x,y,z));
    }
}
