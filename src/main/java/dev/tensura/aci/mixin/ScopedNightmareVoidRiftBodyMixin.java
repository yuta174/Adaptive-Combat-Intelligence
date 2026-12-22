package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedVoidRoutes;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedVoidRoutes.RIFT_BODY,remap=false)
abstract class ScopedNightmareVoidRiftBodyMixin implements ScopedVoidRoutes.RiftHook {
    @Accessor("owner") public abstract UUID aci$voidOwner();
    @Accessor("damage") public abstract float aci$voidDamage();
    @Accessor("scatter") public abstract double aci$voidScatter();
    @Invoker("radius") public abstract double aci$voidRadius();
    @Invoker("life") public abstract int aci$voidLife();

    @WrapOperation(method="open(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;FIDF)Lcom/github/hvnbael/trnightmare/entity/voidserpent/VoidRiftEntity;",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$nativeBody(ServerLevel w,Entity b,Operation<Boolean> stock,ServerLevel original,Vec3 p,LivingEntity a,float n,int life,double scatter,float size){
        return ScopedVoidRoutes.placeRift(w,b,p,a,n,life,scatter,size,()->stock.call(w,b));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$expire(CallbackInfo cb){if(!ScopedVoidRoutes.tick((Entity)(Object)this))cb.cancel();}
    @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> aci$originalRecipient(ServerLevel w,Entity e,AABB box,Predicate<? super Entity> p,Operation<List<Entity>> stock){
        return ScopedVoidRoutes.roster((Entity)(Object)this,w,box,p,test->stock.call(w,e,box,test));
    }
    @WrapOperation(method="tick",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$iframes(LivingEntity t,int value,Operation<Void> stock){
        if(ScopedVoidRoutes.effect((Entity)(Object)this,t))stock.call(t,value);
    }
    @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeDamage(LivingEntity t,DamageSource s,float n,Operation<Boolean> stock){
        return ScopedVoidRoutes.damage((Entity)(Object)this,t,s,n,()->stock.call(t,s,n));
    }
    @WrapOperation(method="scatter",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;randomTeleport(DDDZ)Z"))
    private boolean aci$boundedScatter(LivingEntity t,double x,double y,double z,boolean particles,Operation<Boolean> stock){
        return ScopedVoidRoutes.scatter((Entity)(Object)this,t,x,y,z,()->stock.call(t,x,y,z,particles));
    }
}
