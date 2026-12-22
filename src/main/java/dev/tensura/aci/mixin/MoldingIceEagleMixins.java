package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareMakerMagicConfig.IceMoldingEagles;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedIceEagles;
import dev.tensura.aci.ScopedLegacyIceDragon;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

final class MoldingIceEagleMixins {
    @Pseudo @Mixin(targets=ScopedIceEagles.SKILL,remap=false)
    abstract static class Hook implements ScopedIceEagles.Hook {}
    @Pseudo @Mixin(targets=ScopedIceEagles.BODY,remap=false)
    abstract static class Eagle implements ScopedIceEagles.Mark {
        @Unique private Object aci$eagle;
        @Shadow private DamageSource source;
        public Object aci$eagleLease(){return aci$eagle;}
        public void aci$eagleLease(Object v){aci$eagle=v;}
        public DamageSource aci$eagleSource(){return source;}
        @WrapMethod(method="prey(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;DI)Ljava/util/List;")
        private static List<LivingEntity> aci$launchRoster(ServerLevel w,LivingEntity a,double reach,int count,Operation<List<LivingEntity>> stock){
            return ScopedIceEagles.roster(a,w,reach,count,()->stock.call(w,a,reach,count));
        }
        @WrapOperation(method="launch",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$accept(ServerLevel w,Entity body,Operation<Boolean> stock,ServerLevel world,LivingEntity actor,DamageSource source,float damage,IceMoldingEagles cfg){
            return ScopedIceEagles.spawn(w,body,actor,source,damage,()->stock.call(w,body));
        }
        @WrapMethod(method="tick")
        private void aci$flight(Operation<Void> stock){ScopedIceEagles.tick((Entity)(Object)this,()->stock.call());}
        @WrapMethod(method="prey(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/LivingEntity;")
        private LivingEntity aci$retainedFoe(ServerLevel w,LivingEntity a,Operation<LivingEntity> stock){
            return ScopedIceEagles.prey((Entity)(Object)this,()->stock.call(w,a));
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$contactQuery(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedIceEagles.targets((Entity)(Object)this,w,type,b,p,filter->stock.call(w,type,b,filter));
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$onlyHit(LivingEntity t,DamageSource s,float amount,Operation<Boolean> stock){
            return ScopedIceEagles.hit((Entity)(Object)this,t,s,amount,()->stock.call(t,s,amount));
        }
        @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;secondary(Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakeElement;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$onlyChill(MakeElement type,LivingEntity a,LivingEntity t,Operation<Void> stock){
            if(ScopedIceEagles.secondary((Entity)(Object)this,t,a))stock.call(type,a,t);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.maker.MakerMagic",remap=false)
    abstract static class Effects {
        @WrapOperation(method="secondary",at=@At(value="INVOKE",ordinal=0,target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$originalSlow(LivingEntity t,MobEffectInstance e,Entity owner,Operation<Boolean> stock){
            return ScopedIceEagles.status(t,e,owner)&&ScopedLegacyIceDragon.status(t,e,owner)&&stock.call(t,e,owner);
        }
        @WrapMethod(method="freeze")
        private static void aci$freeze(LivingEntity t,int ticks,Operation<Void> stock){
            if(ScopedIceEagles.freeze(t,ticks)&&ScopedLegacyIceDragon.frost(t,ticks))stock.call(t,ticks);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
    abstract static class Split {
        @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",require=3,
                       at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$direct(LivingEntity t,DamageSource s,float amount,Operation<Boolean> stock,
                   LivingEntity victim,DamageSource original,float initial,float scale,boolean flag){
            return ScopedIceEagles.actualDamage(t,s,original)&&ScopedLegacyIceDragon.direct(t,s,original)&&stock.call(t,s,amount);
        }
        @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",
                       at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$pair(Entity t,DamageSource a,float ad,DamageSource b,float bd,Operation<Boolean> stock,
                   LivingEntity victim,DamageSource original,float initial,float scale,boolean flag){
            return ScopedIceEagles.split(t,a,b,original,()->ScopedLegacyIceDragon.split(t,a,b,original,()->stock.call(t,a,ad,b,bd)));
        }
    }
}
