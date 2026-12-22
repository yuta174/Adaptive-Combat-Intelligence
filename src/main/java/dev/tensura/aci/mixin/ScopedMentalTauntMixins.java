package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMentalTaunt;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedMentalTauntMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",W="Lnet/minecraft/server/level/ServerLevel;",
        A="Lnet/minecraft/world/phys/AABB;",P="Ljava/util/function/Predicate;",
        M="Lnet/minecraft/world/entity/Mob;",SET="setTarget("+L+")V";
    @Pseudo @Mixin(targets=ScopedMentalTaunt.TYPE,remap=false)
    abstract static class Spell implements ScopedMentalTaunt.SkillMarker {
        @WrapMethod(method="onRelease")
        private void aci$oneRealChargedNativeInput(ManasSkillInstance i,LivingEntity a,int age,int k,int m,Operation<Void> stock){
            ScopedMentalTaunt.body(i,a,age,k,m,()->stock.call(i,a,age,k,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$onlyChargeForTheRealNativeLoss(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedMentalTaunt.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;"+A+P+")Ljava/util/List;"),require=1)
        private <T extends Entity> List<T> aci$nativeRosterAlreadyHasOneOriginal(Level w,Class<T> type,AABB a,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedMentalTaunt.scan(w,type,a,()->stock.call(w,type,a,p));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=M+SET),require=1)
        private void aci$requestOnlyTheGenuineOriginalTarget(Mob t,LivingEntity a,Operation<Void> stock){
            ScopedMentalTaunt.offer(t,a,()->stock.call(t,a));
        }
    }
    @Mixin(value=Wolf.class,remap=false)
    abstract static class NaturalClock {
        @WrapOperation(method="aiStep",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/animal/Wolf;updatePersistentAnger("+W+"Z)V"),require=1)
        private void aci$observeOnlyActualNaturalExpiry(Wolf t,ServerLevel w,boolean pause,Operation<Void> stock){
            ScopedMentalTaunt.wolfClock(t,w,pause,()->stock.call(t,w,pause));
        }
    }
    @Mixin(value=Mob.class,remap=false)
    abstract static class Commit implements ScopedMentalTaunt.Goals {
        @Shadow private LivingEntity target;
        @Accessor("targetSelector") public abstract GoalSelector aci$mentalTargets();
        @Inject(method=SET,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$offerOnceWithActualNullPrior(LivingEntity requested,CallbackInfo cb){
            if(!ScopedMentalTaunt.beforeWrite((Mob)(Object)this,requested,target))cb.cancel();
        }
        @WrapOperation(method=SET,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=M+"target:"+L),require=1)
        private void aci$lateRejectAnyRetargetFromNeoForge(Mob mob,LivingEntity changed,Operation<Void> stock,LivingEntity requested){
            ScopedMentalTaunt.commit(mob,changed,requested,target,()->stock.call(mob,changed));
        }
    }
}
