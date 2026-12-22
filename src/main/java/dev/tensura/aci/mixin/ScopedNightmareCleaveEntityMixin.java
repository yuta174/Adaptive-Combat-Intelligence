package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNightmareCleaveBody;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedNightmareCleaveBody.BODY,remap=false)
public abstract class ScopedNightmareCleaveEntityMixin implements ScopedNightmareCleaveBody.Carrier {
    @Shadow private LivingEntity owner;
    @Shadow private Supplier<DamageSource> damageSource;
    @Shadow private float damage;
    @Shadow private double height;
    @Unique private ScopedNightmareCleaveBody.Lease aci$bladeLease;
    @Invoker("getLife") protected abstract int aci$lifeInvoker();
    @Invoker("getWidth") protected abstract float aci$widthInvoker();
    @Invoker("getSpeed") protected abstract float aci$speedInvoker();
    @Invoker("getFacing") protected abstract Vec3 aci$facingInvoker();
    @Override public LivingEntity aci$bladeOwner(){return owner;}
    @Override public Supplier<DamageSource> aci$nativeDamage(){return damageSource;}
    @Override public float aci$bladeDamage(){return damage;}
    @Override public double aci$bladeHeight(){return height;}
    @Override public int aci$bladeLife(){return aci$lifeInvoker();}
    @Override public float aci$bladeSpeed(){return aci$speedInvoker();}
    @Override public float aci$bladeWidth(){return aci$widthInvoker();}
    @Override public Vec3 aci$bladeFacing(){return aci$facingInvoker();}
    @Override public ScopedNightmareCleaveBody.Lease aci$lease(){return aci$bladeLease;}
    @Override public void aci$lease(ScopedNightmareCleaveBody.Lease f){aci$bladeLease=f;}
    @Unique private Entity aci$self(){return (Entity)(Object)this;}
    @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$insert(Level w,Entity entity,Operation<Boolean> call,Level expected,LivingEntity actor){
        return ScopedNightmareCleaveBody.insert(w,entity,actor,()->call.call(w,entity));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$tick(CallbackInfo cb){
        if(!ScopedNightmareCleaveBody.tick(aci$self(),aci$bladeLease))cb.cancel();
    }
    @WrapOperation(method="cut",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$foe(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> nativePred,Operation<List<T>> call){
        return ScopedNightmareCleaveBody.targets(aci$self(),aci$bladeLease,w,b,type,nativePred,p->call.call(w,type,b,p));
    }
    @WrapOperation(method="cut",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$frames(LivingEntity victim,int v,Operation<Void> call){
        ScopedNightmareCleaveBody.frames(aci$self(),aci$bladeLease,victim,v,()->call.call(victim,v));
    }
    @WrapOperation(method="cut",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity victim,DamageSource d,float n,Operation<Boolean> call){
        return ScopedNightmareCleaveBody.hit(aci$self(),aci$bladeLease,victim,d,n,()->call.call(victim,d,n));
    }
}
