package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareMakerMagicConfig.IceMoldingTiger;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLegacyIceDragon;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

final class MoldingIceTigerMixins {
    @Pseudo @Mixin(targets=ScopedLegacyIceDragon.TIGER_SKILL,remap=false)
    abstract static class Hook implements ScopedLegacyIceDragon.Hook {}
    @Pseudo @Mixin(targets=ScopedLegacyIceDragon.TIGER_BODY,remap=false)
    abstract static class Tiger implements ScopedLegacyIceDragon.Mark {
        @Unique private Object aci$iceTigerLease;
        @Shadow private DamageSource source;
        @Shadow public abstract UUID getOwnerUUID();
        public Object aci$iceDragon(){return aci$iceTigerLease;}
        public void aci$iceDragon(Object x){aci$iceTigerLease=x;}
        public UUID aci$iceOwner(){return getOwnerUUID();}
        public LivingEntity aci$iceFocus(){return ((Mob)(Object)this).getTarget();}
        public DamageSource aci$iceSource(){return source;}

        @WrapOperation(method="summon",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$noReplace(Map<?,?> m,Object k,Object body,Operation<Object> stock,
             LivingEntity a,DamageSource s,float bite,float pounce,IceMoldingTiger cfg){
            return ScopedLegacyIceDragon.claim(m,k,body,a,s,pounce,bite,()->stock.call(m,k,body));
        }
        @WrapOperation(method="summon",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$ownSpawn(ServerLevel w,Entity body,Operation<Boolean> stock,
             LivingEntity a,DamageSource s,float bite,float pounce,IceMoldingTiger cfg){
            return ScopedLegacyIceDragon.spawn(w,body,a,()->stock.call(w,body));
        }
        @WrapMethod(method="tick")
        private void aci$tick(Operation<Void> stock){
            ScopedLegacyIceDragon.tick((Entity)(Object)this,()->stock.call());
        }
        @WrapMethod(method="doHurtTarget")
        private boolean aci$onlyOriginalMelee(Entity t,Operation<Boolean> stock){
            return ScopedLegacyIceDragon.canBite((Mob)(Object)this,t)&&stock.call(t);
        }
        @WrapOperation(method="tickPounce",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$pounceQuery(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedLegacyIceDragon.targets(this,w,type,b,p,q->stock.call(w,type,b,q));
        }
        @WrapOperation(method="tickPounce",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$pounce(LivingEntity t,DamageSource s,float v,Operation<Boolean> stock){
            return ScopedLegacyIceDragon.hit(this,t,s,v,false,()->stock.call(t,s,v));
        }
        @WrapOperation(method="doHurtTarget",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$bite(LivingEntity t,DamageSource s,float v,Operation<Boolean> stock){
            return ScopedLegacyIceDragon.hit(this,t,s,v,true,()->stock.call(t,s,v));
        }
        @WrapOperation(method={"tickPounce","doHurtTarget"},require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;secondary(Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakeElement;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$onlyOriginalStatus(MakeElement type,LivingEntity a,LivingEntity t,Operation<Void> stock){
            if(ScopedLegacyIceDragon.ice(this,a,t))stock.call(type,a,t);
        }
    }
}
