package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSoulOffense;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedSoulOffense.MERCILESS,remap=false)
abstract class ScopedMercilessStealMixin implements ScopedSoulOffense.StealHook {
    @WrapMethod(method="onHeld")
    private boolean aci$singleNativeSoulSteal(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
        return ScopedSoulOffense.steal(i,a,ticks,mode,()->stock.call(i,a,ticks,mode));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$actualSoulStealCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedSoulOffense.paySteal(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$onlyOriginalSoulCandidate(Level w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedSoulOffense.roster(a,stock.call(w,type,b,p));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeSoulStealDamage(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedSoulOffense.damage(a,t,d,n,()->stock.call(t,d,n));
    }
}
