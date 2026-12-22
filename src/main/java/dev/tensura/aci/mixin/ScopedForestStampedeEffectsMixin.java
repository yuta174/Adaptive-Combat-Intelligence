package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.skill.unique.ForestGuardianSkill;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedForestStampede;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedForestStampede.COMBAT,remap=false)
public abstract class ScopedForestStampedeEffectsMixin {
    @WrapOperation(method="stampede",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private static boolean aci$debit(LivingEntity a,double ap,double mp,Operation<Boolean> stock,ForestGuardianSkill s,ManasSkillInstance i,LivingEntity caster){
        return ScopedForestStampede.pay(a,ap,mp,i,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="stampede",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$pick(Level w,Class<T> type,AABB area,Predicate<? super T> p,Operation<List<T>> stock,
                                                       ForestGuardianSkill s,ManasSkillInstance i,LivingEntity a){
        return ScopedForestStampede.targets(a,type,area,i,()->stock.call(w,type,area,p));
    }
    @WrapOperation(method="stampede",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private static void aci$frame(LivingEntity t,int value,Operation<Void> stock,ForestGuardianSkill s,ManasSkillInstance i,LivingEntity a){
        if(ScopedForestStampede.frameWrite(a,t,value))stock.call(t,value);
    }
    @WrapOperation(method="stampede",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$damage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock,
                                       ForestGuardianSkill s,ManasSkillInstance i,LivingEntity a){
        return ScopedForestStampede.damage(a,t,d,amount,()->stock.call(t,d,amount));
    }
    @WrapOperation(method="stampede",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void aci$push(LivingEntity t,double x,double y,double z,Operation<Void> stock,ForestGuardianSkill s,ManasSkillInstance i,LivingEntity a){
        if(ScopedForestStampede.push(a,t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="stampede",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$mark(LivingEntity t,boolean value,Operation<Void> stock,ForestGuardianSkill s,ManasSkillInstance i,LivingEntity a){
        if(ScopedForestStampede.motionWrite(a,t,value))stock.call(t,value);
    }
}
