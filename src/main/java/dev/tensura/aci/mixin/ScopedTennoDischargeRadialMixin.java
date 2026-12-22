package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAddonRadial;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="com.github.b4ndithelps.tennogamenolife.ability.skill.intrinsic.SpiritCircuitOverloadSkill",remap=false)
abstract class ScopedTennoDischargeRadialMixin implements ScopedAddonRadial.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo cb){
        if(!ScopedAddonRadial.enter(ScopedAddonRadial.DISCHARGE,i,a,k,m))cb.cancel();
    }
    @WrapOperation(method="releaseOverload",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$roster(Level w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> original,ManasSkillInstance i,LivingEntity a){
        return ScopedAddonRadial.roster(ScopedAddonRadial.DISCHARGE,a,type,b,p,test->original.call(w,type,b,test));
    }
    @WrapOperation(method="releaseOverload",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource s,float n,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a){
        return ScopedAddonRadial.discharge(a,t,s,n,()->original.call(t,s,n));
    }
    @WrapOperation(method="releaseOverload",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void aci$push(LivingEntity t,double x,double y,double z,Operation<Void> original,ManasSkillInstance i,LivingEntity a){
        ScopedAddonRadial.shove(a,t,x,y,z,()->original.call(t,x,y,z));
    }
}
