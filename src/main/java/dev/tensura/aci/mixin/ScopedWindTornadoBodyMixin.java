package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedWindTornado;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.WindTornadoProjectile;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WindTornadoProjectile.class,remap=false)
abstract class ScopedWindTornadoBodyMixin extends TensuraFlyingProjectile implements ScopedWindTornado.BodyHook{
    ScopedWindTornadoBodyMixin(EntityType<? extends Projectile> t,Level w){super(t,w);}
    @Override public boolean shouldBeSaved(){return !ScopedWindTornado.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag n){return !ScopedWindTornado.marked(this)&&super.saveAsPassenger(n);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$boundNativeTick(CallbackInfo ci){
        if(!ScopedWindTornado.step((WindTornadoProjectile)(Object)this))ci.cancel();
    }
    @WrapOperation(method={"tick","applyPull"},at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=2)
    private <T extends Entity> List<T> aci$originalOnly(Level w,Class<T> type,AABB box,Predicate<? super T> each,Operation<List<T>> original){
        if(!ScopedWindTornado.marked(this))return original.call(w,type,box,each);
        Predicate<T> accepted=e->ScopedWindTornado.allow(this,e)&&each.test(e);
        return original.call(w,type,box,accepted);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/magic/WindTornadoProjectile;hitEntity(Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)Z"),require=1)
    private boolean aci$singleNativeBurst(WindTornadoProjectile b,Entity target,ProjectileHitResult result,Operation<Boolean> original){
        return ScopedWindTornado.hitCall(b,target,()->original.call(b,target,result));
    }
    @WrapOperation(method="tick",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),require=1)
    private void aci$noLoanedDirectIFrames(Entity t,int time,Operation<Void> original){
        // The unmastered body's exact constructor has this flag off; never grant foreign changes.
        if(!ScopedWindTornado.marked(this))original.call(t,time);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/magic/WindTornadoProjectile;shootBlades(I)V"),require=1)
    private void aci$preventForeignChildren(WindTornadoProjectile b,int count,Operation<Void> original){
        if(!ScopedWindTornado.marked(this)||count==0)original.call(b,count);
    }
    @WrapOperation(method="applyPull",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),require=1)
    private void aci$exactNativePull(LivingEntity t,Vec3 v,Operation<Void> original){
        if(ScopedWindTornado.pull((WindTornadoProjectile)(Object)this,t,v))original.call(t,v);
    }
}
