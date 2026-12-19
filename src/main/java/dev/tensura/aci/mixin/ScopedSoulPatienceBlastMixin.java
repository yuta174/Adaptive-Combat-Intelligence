package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSoulPatience;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.entity.humansoul.PatienceBlastEntity",remap=false)
abstract class ScopedSoulPatienceBlastMixin implements ScopedSoulPatience.ScopedBlast {
    @Unique private Entity aci$body(){return (Entity)(Object)this;}
    @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$insert(Level w,Entity e,Operation<Boolean> o){
        return ScopedSoulPatience.insert(w,e,()->o.call(w,e));
    }
    @WrapMethod(method="tick")
    private void aci$tick(Operation<Void> o){ScopedSoulPatience.tick(aci$body(),()->o.call());}
    @WrapOperation(method="strikeMovingTargets",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$select(ServerLevel w,Class<T> kind,AABB extent,Predicate<? super T> predicate,Operation<List<T>> o){
        return ScopedSoulPatience.select(aci$body(),kind,extent,predicate,p->o.call(w,kind,extent,p));
    }
    @WrapOperation(method="strikeMovingTargets",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource s,float n,Operation<Boolean> o){
        return ScopedSoulPatience.damage(aci$body(),t,s,n,()->o.call(t,s,n));
    }
}
