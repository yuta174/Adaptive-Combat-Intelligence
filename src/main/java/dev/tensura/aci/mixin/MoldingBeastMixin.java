package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedMoldings;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity",remap=false)
abstract class MoldingBeastMixin {
    @WrapOperation(method="summon",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$leaseBeforeJoin(ServerLevel l,Entity b,Operation<Boolean> stock,@Local(argsOnly=true,ordinal=0) LivingEntity creator){
        return ScopedMoldings.spawn(l,b,creator,()->stock.call(l,b));
    }
    @WrapOperation(method={"summon","tick"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/IceMolding;ownerFocus(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$nativeTarget(LivingEntity a,Entity b,double range,Operation<LivingEntity> stock){
        var t=stock.call(a,b,range);
        return b instanceof MoldBeastEntity m?ScopedMoldings.focus(m,t):t;
    }
    @WrapOperation(method="tickBurrow",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/entity/maker/MoldBeastEntity;groundSpot(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$loadedWyrmGround(MoldBeastEntity b,LivingEntity owner,Vec3 near,Operation<Vec3> stock){
        return ScopedMoldings.wyrmGround(b,owner,near,()->stock.call(b,owner,near));
    }
    @WrapOperation(method="tickBurrow",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/entity/maker/MoldBeastEntity;teleportTo(DDD)V"))
    private void aci$exactWyrmLanding(MoldBeastEntity b,double x,double y,double z,Operation<Void> stock){
        if(ScopedMoldings.wyrmWarp(b,new Vec3(x,y,z)))stock.call(b,x,y,z);
    }
    @WrapOperation(method="tickActive",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodBinds;bind(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;IZZ)I"))
    private int aci$nativeThorn(LivingEntity a,LivingEntity t,int ticks,boolean fire,boolean loose,Operation<Integer> stock){
        return ScopedMoldings.thornBind((MoldBeastEntity)(Object)this,a,t,ticks,fire,loose,()->stock.call(a,t,ticks,fire,loose));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$retire(CallbackInfo ci){if(ScopedMoldings.retire((MoldBeastEntity)(Object)this))ci.cancel();}
    @Inject(method="canAttack",at=@At("HEAD"),cancellable=true)
    private void aci$notOtherTargets(LivingEntity t,CallbackInfoReturnable<Boolean> ci){if(!ScopedMoldings.permit((MoldBeastEntity)(Object)this,t))ci.setReturnValue(false);}
    @Inject(method="doHurtTarget",at=@At("HEAD"),cancellable=true)
    private void aci$notOtherContacts(Entity t,CallbackInfoReturnable<Boolean> ci){if(!ScopedMoldings.permit((MoldBeastEntity)(Object)this,t))ci.setReturnValue(false);}
    @ModifyExpressionValue(method={"tickActive","erupt"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$filterSpecial(List<LivingEntity> stock){return ScopedMoldings.recipients((MoldBeastEntity)(Object)this,stock);}
    @ModifyExpressionValue(method="taunt",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Mob> aci$originalTaunt(List<Mob> stock){return ScopedMoldings.tauntTargets((MoldBeastEntity)(Object)this,stock);}
    @WrapOperation(method="taunt",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$tauntOnly(Mob t,LivingEntity recipient,Operation<Void> stock){
        if(ScopedMoldings.taunt((MoldBeastEntity)(Object)this,t,recipient))stock.call(t,recipient);
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$oneRecipient(LivingEntity t,DamageSource damage,float power,Operation<Boolean> stock){
        return ScopedMoldings.permit((MoldBeastEntity)(Object)this,t)&&stock.call(t,damage,power);
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;secondary(Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakeElement;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$oneStatus(MakeElement e,LivingEntity a,LivingEntity t,Operation<Void> stock){
        if(ScopedMoldings.permit((MoldBeastEntity)(Object)this,t))stock.call(e,a,t);
    }
    @WrapOperation(method={"tickActive","erupt"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void aci$oneImpulse(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        if(ScopedMoldings.permit((MoldBeastEntity)(Object)this,t))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickActive",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$oneEffect(LivingEntity t,MobEffectInstance effect,Entity by,Operation<Boolean> stock){
        return ScopedMoldings.permit((MoldBeastEntity)(Object)this,t)&&stock.call(t,effect,by);
    }
}
