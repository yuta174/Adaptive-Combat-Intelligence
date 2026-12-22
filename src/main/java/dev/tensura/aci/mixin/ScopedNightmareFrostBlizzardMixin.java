package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFrostBlizzard;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedFrostBlizzard.IMPL,remap=false)
abstract class ScopedNightmareFrostBlizzardMixin implements ScopedFrostBlizzard.Hook {
    @WrapMethod(method="onHeld")
    private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int n,int m,Operation<Boolean> stock){
        return ScopedFrostBlizzard.held(a,i,n,m,()->stock.call(i,a,n,m));
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int n,int k,int m,Operation<Void> stock){
        ScopedFrostBlizzard.release(a,i,k,m,()->stock.call(i,a,n,k,m));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$nativeAura(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedFrostBlizzard.aura(a,ap,mp,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method={"onHeld","onRelease"},require=3,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$removeOwnCue(LivingEntity a,Holder<MobEffect> kind,Operation<Boolean> stock){
        return ScopedFrostBlizzard.removeCue(a,kind,()->stock.call(a,kind));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$addOwnCue(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock){
        return ScopedFrostBlizzard.addCue(a,e,()->stock.call(a,e));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$foeOnly(Level w,Class<T> k,AABB box,Predicate<? super T> p,Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a,int n,int m){
        return ScopedFrostBlizzard.roster(a,k,box,p,test->stock.call(w,k,box,test));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$nativeIframes(LivingEntity t,int v,Operation<Void> stock,ManasSkillInstance i,LivingEntity a,int n,int m){
        if(ScopedFrostBlizzard.iframes(a,t))stock.call(t,v);
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeDamage(LivingEntity t,DamageSource s,float v,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int n,int m){
        return ScopedFrostBlizzard.hit(a,t,s,v,()->stock.call(t,s,v));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeChill(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
        return ScopedFrostBlizzard.installChill(t,e,a,()->stock.call(t,e,a));
    }
}
