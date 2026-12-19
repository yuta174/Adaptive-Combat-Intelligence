package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareMakerMagicConfig.IceMoldingDragon;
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
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

final class MoldingIceDragonMixins {
    @Pseudo @Mixin(targets=ScopedLegacyIceDragon.SKILL,remap=false)
    abstract static class Hook implements ScopedLegacyIceDragon.Hook {}
    @Pseudo @Mixin(targets=ScopedLegacyIceDragon.BODY,remap=false)
    abstract static class Dragon implements ScopedLegacyIceDragon.Mark {
        @Unique private Object aci$iceDragonLease;
        @Shadow private LivingEntity focus;
        @Shadow private DamageSource source;
        @Shadow public abstract UUID getOwnerUUID();
        public Object aci$iceDragon(){return aci$iceDragonLease;}
        public void aci$iceDragon(Object x){aci$iceDragonLease=x;}
        public UUID aci$iceOwner(){return getOwnerUUID();}
        public LivingEntity aci$iceFocus(){return focus;}
        public DamageSource aci$iceSource(){return source;}
        @WrapOperation(method="summon",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$claimVacant(Map<?,?> map,Object k,Object body,Operation<Object> stock,
             LivingEntity caster,DamageSource s,float breath,float dive,IceMoldingDragon cfg){
            return ScopedLegacyIceDragon.claim(map,k,body,caster,s,breath,dive,()->stock.call(map,k,body));
        }
        @WrapOperation(method="summon",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$spawn(ServerLevel w,Entity body,Operation<Boolean> stock,
             LivingEntity caster,DamageSource s,float breath,float dive,IceMoldingDragon cfg){
            return ScopedLegacyIceDragon.spawn(w,body,caster,()->stock.call(w,body));
        }
        @WrapMethod(method="tick")
        private void aci$tick(Operation<Void> stock){
            ScopedLegacyIceDragon.tick((Entity)(Object)this,()->stock.call());
        }
        @WrapOperation(method="refreshFocus",require=3,
             at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/entity/maker/IceDragonEntity;focus:Lnet/minecraft/world/entity/LivingEntity;",opcode=Opcodes.PUTFIELD))
        private void aci$noNewFocus(@org.spongepowered.asm.mixin.injection.Coerce Object dragon,LivingEntity wanted,Operation<Void> stock){
            stock.call(dragon,ScopedLegacyIceDragon.focus(this,wanted));
        }
        @WrapOperation(method="breathe",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$onlyBreathFoe(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedLegacyIceDragon.targets(this,w,type,b,p,q->stock.call(w,type,b,q));
        }
        @WrapOperation(method="breathe",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$breath(LivingEntity t,DamageSource s,float v,Operation<Boolean> stock){
            return ScopedLegacyIceDragon.hit(this,t,s,v,false,()->stock.call(t,s,v));
        }
        @WrapOperation(method="tryBite",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$bite(LivingEntity t,DamageSource s,float v,Operation<Boolean> stock){
            return ScopedLegacyIceDragon.hit(this,t,s,v,true,()->stock.call(t,s,v));
        }
        @WrapOperation(method="tryBite",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;secondary(Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakeElement;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$secondary(MakeElement type,LivingEntity caster,LivingEntity foe,Operation<Void> stock){
            if(ScopedLegacyIceDragon.ice(this,caster,foe))stock.call(type,caster,foe);
        }
    }
}
