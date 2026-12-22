package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedKyuremPulse;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedKyuremPulse.SKILL,remap=false)
abstract class ScopedMysticKyuremPulseMixin implements ScopedKyuremPulse.Hook {
    @WrapMethod(method="onHeld")
    private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int t,int mode,Operation<Boolean> stock){
        return ScopedKyuremPulse.hold(a,i,t,mode,()->stock.call(i,a,t,mode));
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int k,int mode,Operation<Void> stock){
        ScopedKyuremPulse.release(a,i,tick,k,mode,()->stock.call(i,a,tick,k,mode));
    }
    @WrapOperation(method="onHeld",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedKyuremPulse.pay(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$roster(Level w,Class<T> k,AABB b,Predicate<? super T> p,Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a,int tick,int mode){
        return ScopedKyuremPulse.roster(a,k,b,p,test->stock.call(w,k,b,test));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$ray(LivingEntity a,double range,boolean x,boolean y,Operation<LivingEntity> stock){
        return ScopedKyuremPulse.ray(a,range,()->stock.call(a,range,x,y));
    }
    @WrapOperation(method="onHeld",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource s,float n,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int tick,int mode){
        return ScopedKyuremPulse.damage(a,t,s,n,()->stock.call(t,s,n));
    }
    @WrapOperation(method="onHeld",require=3,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$slow(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int m,Operation<Boolean> stock){
        return ScopedKyuremPulse.effect(t,e,a,skill,m,()->stock.call(t,e,a,skill,m));
    }
}
