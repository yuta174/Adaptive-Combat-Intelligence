package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareRadial;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.battlewill.OverwhelmingPresenceSkill",remap=false)
abstract class ScopedNightmareRadialPresenceMixin implements ScopedNightmareRadial.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$scope(ManasSkillInstance i,LivingEntity a,int key,int m,CallbackInfo cb){
        if(!ScopedNightmareRadial.enter(a,i,key,m,true))cb.cancel();
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$pay(LivingEntity a,double ap,double mp,Operation<Boolean> original,ManasSkillInstance i,LivingEntity caster,int k,int m){
        return ScopedNightmareRadial.debit(a,i,m,true,ap,mp,()->original.call(a,ap,mp));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$target(ServerLevel w,Class<T> t,AABB b,Predicate<? super T> p,Operation<List<T>> original,ManasSkillInstance i,LivingEntity a,int k,int m){
        return ScopedNightmareRadial.targets(a,b,t,p,test->original.call(w,t,b,test));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$debuff(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> original){
        return ScopedNightmareRadial.apply(t,e,a,()->original.call(t,e,a));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$blockLowRatio(Mob t,LivingEntity next,Operation<Void> original,ManasSkillInstance i,LivingEntity a,int k,int m){
        ScopedNightmareRadial.vetoLowRatio(a);original.call(t,next);
    }
}