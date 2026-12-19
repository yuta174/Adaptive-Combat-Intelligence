package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGracePulses;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedGracePulses.FLASH,remap=false)
abstract class ScopedGraceFlashMixin implements ScopedGracePulses.Hook {
    @WrapMethod(method="onPressed")
    private void aci$pressed(ManasSkillInstance i,LivingEntity a,int slot,int mode,Operation<Void> stock){
        if(ScopedGracePulses.enter(i,a,slot,mode))stock.call(i,a,slot,mode);
    }
    @WrapOperation(method={"golden","ruby"},require=2,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$onlyFoe(ServerLevel w,Class<T> c,AABB box,Predicate<? super T> p,Operation<List<T>> stock,
                                      ManasSkillInstance i,LivingEntity a,ServerLevel level){
        return ScopedGracePulses.targets(a,w,c,box,p,x->stock.call(w,c,box,x));
    }
    @WrapOperation(method="golden",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private void aci$push(LivingEntity t,double x,double y,double z,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,ServerLevel w){
        if(ScopedGracePulses.push(a,t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="golden",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private void aci$mark(LivingEntity t,boolean value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,ServerLevel w){
        if(ScopedGracePulses.mark(a,t))stock.call(t,value);
    }
    @WrapOperation(method="ruby",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$status(LivingEntity t,MobEffectInstance e,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,ServerLevel w){
        return ScopedGracePulses.effect(a,t,e)&&stock.call(t,e);
    }
    @WrapOperation(method="ruby",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$stopFight(Mob t,LivingEntity next,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,ServerLevel w){
        if(ScopedGracePulses.clearTarget(a,t,next))stock.call(t,next);
    }
}
