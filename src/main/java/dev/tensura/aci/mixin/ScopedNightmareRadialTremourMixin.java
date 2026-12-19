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
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.earth.EarthTremourMagic",remap=false)
abstract class ScopedNightmareRadialTremourMixin implements ScopedNightmareRadial.Hook {
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$scope(ManasSkillInstance i,LivingEntity a,int key,int m,int held,CallbackInfo cb){
        if(!ScopedNightmareRadial.enter(a,i,key,m,false))cb.cancel();
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> original){
        return ScopedNightmareRadial.debit(a,i,m,false,0,0,()->original.call(a,i,m));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$target(Level w,Class<T> t,AABB b,Predicate<? super T> p,Operation<List<T>> original,ManasSkillInstance i,LivingEntity a,int k,int m,int tick){
        return ScopedNightmareRadial.targets(a,b,t,p,test->original.call(w,t,b,test));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hurt(LivingEntity t,DamageSource d,float n,Operation<Boolean> original){return ScopedNightmareRadial.damage(t,d,n,()->original.call(t,d,n));}
}