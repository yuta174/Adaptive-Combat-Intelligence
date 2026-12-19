package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedThunderOrb;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.ThunderSphereProjectile;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ThunderSphereProjectile.class,remap=false)
abstract class ScopedThunderOrbBodyMixin extends TensuraFlyingProjectile implements ScopedThunderOrb.WovenBody {
    ScopedThunderOrbBodyMixin(EntityType<? extends Projectile> t,Level w){super(t,w);}
    @Override public boolean shouldBeSaved(){return !ScopedThunderOrb.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag n){return !ScopedThunderOrb.marked(this)&&super.saveAsPassenger(n);}
    @WrapMethod(method="tick")
    private void aci$leasedOrbMotion(Operation<Void> stock){
        ScopedThunderOrb.tick((ThunderSphereProjectile)(Object)this,()->stock.call());
    }
    @WrapMethod(method="onHit")
    private void aci$noBlockImpactBolt(HitResult h,Operation<Void> stock){
        if(!ScopedThunderOrb.marked(this))stock.call(h);
    }
    @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$originalPeriodicRoster(Level w,Class<T> type,AABB box,Predicate<? super T> filter,Operation<List<T>> stock){
        return ScopedThunderOrb.roster((ThunderSphereProjectile)(Object)this,w,type,box,filter,p->stock.call(w,type,box,p));
    }
    @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$exactPeriodicBolt(Level w,Entity e,Operation<Boolean> stock){
        return ScopedThunderOrb.bolt((ThunderSphereProjectile)(Object)this,w,e,()->stock.call(w,e));
    }
}
