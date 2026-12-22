package dev.tensura.aci.mixin;
import com.simplygray.tensuraaddon.entity.SkillFxEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedAscensionDisintegration;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.List;
import java.util.function.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedDisintegrationProviderMixins {
 private static final String FX="Lcom/simplygray/tensuraaddon/entity/SkillFxEntity;";
 private static final String KIND="Lcom/simplygray/tensuraaddon/entity/SkillFxEntity$Kind;";
 private static final String LW="Lnet/minecraft/world/level/Level;";
 private static final String SW="Lnet/minecraft/server/level/ServerLevel;";
 private static final String E="Lnet/minecraft/world/entity/Entity;";
 private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
 private static final String V="Lnet/minecraft/world/phys/Vec3;";
 private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
 @Pseudo @Mixin(targets=ScopedAscensionDisintegration.TYPE,remap=false)
 abstract static class Skill implements ScopedAscensionDisintegration.SkillWoven {
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
    private LivingEntity aci$ray(LivingEntity a,double range,boolean liquid,Operation<LivingEntity> stock,ManasSkillInstance i){
        return ScopedAscensionDisintegration.aim(a,i,range,liquid,()->stock.call(a,range,liquid));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
    private void aci$bill(IExistence x,double balance,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedAscensionDisintegration.debit(a,i,x,balance,()->stock.call(x,balance));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
        FX+"spawn("+KIND+LW+E+E+V+"F)"+FX))
    private SkillFxEntity aci$nativeTower(SkillFxEntity.Kind k,Level world,Entity a,Entity t,Vec3 point,float size,Operation<SkillFxEntity> stock,
            ManasSkillInstance i,LivingEntity caster){
        return ScopedAscensionDisintegration.spawn(caster,i,k,world,a,t,point,size,()->stock.call(k,world,a,t,point,size));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=FX+"everyTick(Ljava/util/function/Consumer;)"+FX))
    private SkillFxEntity aci$paidFreezeTicks(SkillFxEntity p,Consumer<SkillFxEntity> action,Operation<SkillFxEntity> stock,
            ManasSkillInstance i,LivingEntity a){
        return stock.call(p,ScopedAscensionDisintegration.ticker(a,i,p,action));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=FX+"strikeAt(ILjava/lang/Runnable;)"+FX))
    private SkillFxEntity aci$paidStrike(SkillFxEntity p,int tick,Runnable action,Operation<SkillFxEntity> stock,
            ManasSkillInstance i,LivingEntity a){
        return stock.call(p,tick,ScopedAscensionDisintegration.strike(a,i,p,tick,action));
    }
    @WrapMethod(method="freeze")
    private static void aci$originalFreeze(LivingEntity t,Vec3 at,Operation<Void> stock){
        ScopedAscensionDisintegration.freeze(t,at,()->stock.call(t,at));
    }
    @WrapOperation(method="freeze",require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement("+V+")V"))
    private static void aci$originalZero(LivingEntity t,Vec3 v,Operation<Void> stock){ScopedAscensionDisintegration.zero(t,v,()->stock.call(t,v));}
    @WrapOperation(method="freeze",require=1,at=@At(value="INVOKE",target=L+"teleportTo(DDD)V"))
    private static void aci$originalTeleport(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        ScopedAscensionDisintegration.teleport(t,x,y,z,()->stock.call(t,x,y,z));
    }
    @WrapOperation(method="freeze",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"))
    private static void aci$originalStop(PathNavigation nav,Operation<Void> stock){ScopedAscensionDisintegration.stop(nav,()->stock.call(nav));}
    @WrapOperation(method="freeze",require=1,at=@At(value="INVOKE",target=L+"forceAddEffect(Lnet/minecraft/world/effect/MobEffectInstance;"+E+")V"))
    private static void aci$originalPrivateParalysis(LivingEntity t,MobEffectInstance e,Entity a,Operation<Void> stock){
        ScopedAscensionDisintegration.offer(t,e,a,()->stock.call(t,e,a));
    }
    @WrapMethod(method="strike")
    private static void aci$originalStrike(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource src,float amount,Vec3 at,float size,Operation<Void> stock){
        ScopedAscensionDisintegration.strikeBody(w,a,t,src,amount,at,size,()->stock.call(w,a,t,src,amount,at,size));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private static void aci$originalIframes(LivingEntity t,int ticks,Operation<Void> stock){
        ScopedAscensionDisintegration.iframes(t,ticks,()->stock.call(t,ticks));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
    private static boolean aci$originalPhysical(LivingEntity t,DamageSource source,float raw,Operation<Boolean> stock){
        return ScopedAscensionDisintegration.physical(t,source,raw,()->stock.call(t,source,raw));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt("+L+E+D+"F)Z"))
    private static boolean aci$originalSpirit(LivingEntity t,Entity a,DamageSource source,float raw,Operation<Boolean> stock){
        return ScopedAscensionDisintegration.spirit(t,a,source,raw,()->stock.call(t,a,source,raw));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",target=
        SW+"getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <X extends Entity> List<X> aci$noForeignRoster(ServerLevel w,Class<X> cls,AABB area,Predicate<? super X> test,Operation<List<X>> stock){
        return ScopedAscensionDisintegration.occupants(w,cls,area,()->stock.call(w,cls,area,test));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",target=
        "Lcom/simplygray/tensuraaddon/magic/DisintegrationMagic;crater("+SW+V+"F)V"))
    private static void aci$noScopedTerrain(ServerLevel w,Vec3 at,float range,Operation<Void> stock){
        ScopedAscensionDisintegration.crater(()->stock.call(w,at,range));
    }
 }
 @Pseudo @Mixin(targets="com.simplygray.tensuraaddon.entity.SkillFxEntity",remap=false)
 abstract static class Body implements ScopedAscensionDisintegration.BodyWoven {
    @WrapOperation(method="spawn",require=1,at=@At(value="INVOKE",target=LW+"addFreshEntity("+E+")Z"))
    private static boolean aci$actualWorldInsertion(Level w,Entity e,Operation<Boolean> stock){
        return ScopedAscensionDisintegration.insert(w,e,()->stock.call(w,e));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$scopedBodyTick(CallbackInfo ci){
        if(!ScopedAscensionDisintegration.tickBody((SkillFxEntity)(Object)this))ci.cancel();
    }
 }
 private ScopedDisintegrationProviderMixins(){}
}

