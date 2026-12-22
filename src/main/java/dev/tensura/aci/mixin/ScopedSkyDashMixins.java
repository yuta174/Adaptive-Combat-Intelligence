package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSkyDash;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedSkyDashMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",A="Lnet/minecraft/world/phys/AABB;",
        E="Lnet/minecraft/world/entity/Entity;",V="Lnet/minecraft/world/phys/Vec3;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",F="Ljava/util/function/Predicate;",
        P="Lnet/minecraft/world/entity/projectile/Projectile;",AR="Lnet/minecraft/world/entity/projectile/AbstractArrow;",
        Q="Lnet/minecraft/world/entity/projectile/ProjectileDeflection;",H="Lnet/minecraft/world/phys/HitResult;";
    @Pseudo @Mixin(targets=ScopedSkyDash.TYPE,remap=false)
    abstract static class Skill implements ScopedSkyDash.Woven {
        @WrapMethod(method="onRelease")
        private void aci$realScopedRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int m,Operation<Void> stock){
            ScopedSkyDash.onRelease(i,a,age,key,m,()->stock.call(i,a,age,key,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$oneNativeBill(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedSkyDash.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"),require=1)
        private void aci$realNativeSelfDash(LivingEntity a,double x,double y,double z,Operation<Void> stock){
            ScopedSkyDash.motion(a,x,y,z,()->stock.call(a,x,y,z));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;"+A+F+")Ljava/util/List;"),require=1)
        private <T extends Entity> List<T> aci$oneGenuinelyAdmittedOrdinaryProjectile(Level w,Class<T> t,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedSkyDash.scope(w,t,b,()->stock.call(w,t,b,p));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=P+"setDeltaMovement("+V+")V"),require=1)
        private void aci$reverseStockVelocityWithSameOwner(Projectile p,Vec3 v,Operation<Void> stock){
            ScopedSkyDash.reverse(p,v,()->stock.call(p,v));
        }
    }
    @Mixin(value=AbstractSkeleton.class,remap=false)
    abstract static class Origin {
        @WrapOperation(method="performRangedAttack",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity("+E+")Z"),require=1)
        private boolean aci$actualSkeletonAiLeavesOneNativeArrow(Level w,Entity b,Operation<Boolean> stock,LivingEntity original,float power){
            return ScopedSkyDash.launched(w,b,(LivingEntity)(Object)this,original,()->stock.call(w,b));
        }
    }
    @Mixin(value=Projectile.class,remap=false)
    abstract static class Owner implements ScopedSkyDash.ProjectileState {
        @Accessor("leftOwner") public abstract boolean aci$leftOwner();
    }
    @Mixin(value=AbstractArrow.class,remap=false)
    abstract static class Flight implements ScopedSkyDash.ArrowState {
        @Accessor("inGround") public abstract boolean aci$inGround();
        @WrapMethod(method="tick")
        private void aci$actualBoundedVanillaFlight(Operation<Void> stock){
            ScopedSkyDash.flight((AbstractArrow)(Object)this,()->stock.call());
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=AR+"hitTargetOrDeflectSelf("+H+")"+Q),require=1)
        private ProjectileDeflection aci$allowOnlyOriginalNativeHit(AbstractArrow b,HitResult h,Operation<ProjectileDeflection> stock){
            return ScopedSkyDash.contact(b,h)?stock.call(b,h):ProjectileDeflection.NONE;
        }
        @WrapMethod(method="onHitEntity")
        private void aci$preserveCompleteOriginalArrowHit(EntityHitResult h,Operation<Void> stock){
            ScopedSkyDash.onHit((AbstractArrow)(Object)this,h,()->stock.call(h));
        }
        @WrapOperation(method="onHitEntity",at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"),require=1)
        private boolean aci$actualArrowSourceOnOriginalOnly(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedSkyDash.rawHurt(t,d,n,()->stock.call(t,d,n));
        }
    }
    @Mixin(value=Entity.class,remap=false)
    abstract static class NoSave {
        @WrapMethod(method={"save","saveAsPassenger"})
        private boolean aci$neverPersistAnOwnedReturn(CompoundTag n,Operation<Boolean> stock){
            return !ScopedSkyDash.marked((Entity)(Object)this)&&stock.call(n);
        }
    }
}
