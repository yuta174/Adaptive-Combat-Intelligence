package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.VOID_ENTITIES+"GravityWellEntity",remap=false)
public abstract class ScopedVoidMagicWellMixin implements GrimoireBursts.VoidWell {
    @Unique private GrimoireBursts.Frame aci$scope;
    @Shadow private UUID owner;
    @Shadow private DamageSource source;
    @Shadow private float pulseDamage;
    @Shadow private float implodeDamage;
    @Shadow private double pull;
    @Shadow public abstract int life();
    @Shadow public abstract float radius();
    public GrimoireBursts.Frame aci$voidWell(){return aci$scope;}
    public void aci$voidWell(GrimoireBursts.Frame f){aci$scope=f;}
    public UUID aci$owner(){return owner;}
    public DamageSource aci$source(){return source;}
    public float aci$damage(){return pulseDamage;}
    public float aci$implode(){return implodeDamage;}
    public double aci$pull(){return pull;}
    public int aci$life(){return life();}
    public float aci$radius(){return radius();}
    @WrapOperation(method="open",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$admit(ServerLevel world,Entity e,Operation<Boolean> stock,ServerLevel w,Vec3 p,LivingEntity a,
                                    DamageSource source,float radius,int life,float pulse,float implode,double pull){
        return GrimoireBursts.admitVoidWell(world,e,a,source,p,()->stock.call(world,e));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$dropInvalid(CallbackInfo ci){
        var self=(Entity)(Object)this;
        if(GrimoireBursts.voidWellInvalid(self)){self.discard();ci.cancel();}
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/entity/voidserpent/VoidTargets;around(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"),require=2)
    private List<LivingEntity> aci$originalVictims(ServerLevel w,LivingEntity a,Entity excluded,Vec3 p,double r,Operation<List<LivingEntity>> stock){
        return GrimoireBursts.voidWellTargets((Entity)(Object)this,w,a,excluded,p,r,()->stock.call(w,a,excluded,p,r));
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",ordinal=0))
    private boolean aci$implosion(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
        return GrimoireBursts.voidWellHit((Entity)(Object)this,t,d,n,true,()->stock.call(t,d,n));
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",ordinal=1))
    private boolean aci$pulse(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
        return GrimoireBursts.voidWellHit((Entity)(Object)this,t,d,n,false,()->stock.call(t,d,n));
    }
    @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD),require=2)
    private void aci$protectIFrames(LivingEntity t,int ticks,Operation<Void> stock){
        if(GrimoireBursts.voidWellWrite((Entity)(Object)this,t))stock.call(t,ticks);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),require=2)
    private void aci$onlyMoveOriginal(LivingEntity t,Vec3 v,Operation<Void> stock){
        if(GrimoireBursts.voidWellWrite((Entity)(Object)this,t))stock.call(t,v);
    }
    @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=2)
    private void aci$markOriginal(LivingEntity t,boolean dirty,Operation<Void> stock){
        if(GrimoireBursts.voidWellWrite((Entity)(Object)this,t))stock.call(t,dirty);
    }
    @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD))
    private void aci$fallOriginal(LivingEntity t,float n,Operation<Void> stock){
        if(GrimoireBursts.voidWellWrite((Entity)(Object)this,t))stock.call(t,n);
    }
}
