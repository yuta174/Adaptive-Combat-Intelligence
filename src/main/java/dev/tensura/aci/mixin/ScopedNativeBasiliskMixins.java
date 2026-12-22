package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedNativeBasilisk;
import dev.tensura.aci.ScopedNativeHound;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.EntityEvents;
import io.github.manasmods.tensura.entity.monster.BasiliskEntity;
import io.github.manasmods.tensura.entity.projectile.MonsterSpitProjectile;
import io.github.manasmods.tensura.entity.template.subclass.SpittingRangedMonster;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.tslat.smartbrainlib.api.core.behaviour.custom.attack.LeapAtTarget;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedNativeBasiliskMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.monster.BasiliskEntity",remap=false)
    abstract class Body {
        @WrapOperation(method="lambda$getFightTasks$7",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/monster/BasiliskEntity;performRangedAttack(Lnet/minecraft/world/entity/LivingEntity;DDLnet/minecraft/world/phys/Vec3;)V"))
        private void aci$nativeBasiliskLaunch(BasiliskEntity body,LivingEntity foe,double speed,double divergence,Vec3 offset,Operation<Void> stock){
            ScopedNativeBasilisk.fire(body,foe,speed,divergence,offset,()->stock.call(body,foe,speed,divergence,offset));
        }

        @WrapOperation(method="lambda$getFightTasks$11",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/monster/BasiliskEntity;doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z"))
        private static boolean aci$nativeTailContact(BasiliskEntity body,Entity foe,float factor,Operation<Boolean> stock){
            return ScopedNativeBasilisk.tail(body,foe,factor,()->stock.call(body,foe,factor));
        }

        @Inject(method="mountAbility",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noPrivateMountAbility(Player rider,CallbackInfo cb){
            if(ScopedNativeBasilisk.body((Entity)(Object)this))cb.cancel();
        }

        @Inject(method="spitHit",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$onlyActualSpitBodyContact(LivingEntity t,CallbackInfo cb){
            if(!ScopedNativeBasilisk.enter((BasiliskEntity)(Object)this,t))cb.cancel();
        }

        @WrapOperation(method="spitHit",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$nativePetrificationDamage(LivingEntity t,DamageSource source,float damage,Operation<Boolean> stock){
            return ScopedNativeBasilisk.damage((BasiliskEntity)(Object)this,t,source,damage,()->stock.call(t,source,damage));
        }

        @WrapOperation(method="spitHit",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$nativeFirstPetrification(LivingEntity t,MobEffectInstance status,Entity source,Operation<Boolean> stock){
            return ScopedNativeBasilisk.offer((BasiliskEntity)(Object)this,t,status,source,()->stock.call(t,status,source));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.subclass.SpittingRangedMonster",remap=false)
    interface Factory {
        @WrapOperation(method="performRangedAttack(Lnet/minecraft/world/entity/LivingEntity;DDLnet/minecraft/world/phys/Vec3;)V",
            require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$boundNativeSpitBody(Level world,Entity e,Operation<Boolean> stock){
            return ScopedNativeHound.insert(world,e,()->ScopedNativeBasilisk.insert(world,e,()->stock.call(world,e)));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.projectile.MonsterSpitProjectile",remap=false)
    abstract class Spit {
        @WrapMethod(method="tick")
        private void aci$expirePrivateSpit(Operation<Void> stock){
            var p=(MonsterSpitProjectile)(Object)this;
            ScopedNativeHound.tick(p,()->ScopedNativeBasilisk.tick(p,()->stock.call()));
        }

        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitEvent;hit(Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/entity/projectile/Projectile;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;)V"))
        private void aci$scopeOriginalHitBeforeProviderListener(EntityEvents.ProjectileHitEvent bus,HitResult raw,Projectile p,
            Changeable<ProjectileDeflection> deflection,Changeable<EntityEvents.ProjectileHitResult> result,Operation<Void> stock){
            var self=(MonsterSpitProjectile)(Object)this;
            ScopedNativeHound.hitEvent(self,raw,()->ScopedNativeBasilisk.beforeHitEvent(self,raw,
                ()->stock.call(bus,raw,p,deflection,result)));
        }

        @WrapMethod(method="onHit")
        private void aci$petrificationContactOnly(HitResult raw,Operation<Void> stock){
            var p=(MonsterSpitProjectile)(Object)this;
            ScopedNativeHound.onHit(p,raw,()->ScopedNativeBasilisk.onHit(p,raw,()->stock.call(raw)));
        }

        @WrapOperation(method="onHit",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/template/subclass/SpittingRangedMonster;impactEffect(Lio/github/manasmods/tensura/entity/projectile/MonsterSpitProjectile;DDD)V"))
        private void aci$fullNativeHoundImpact(SpittingRangedMonster owner,MonsterSpitProjectile p,double x,double y,double z,Operation<Void> stock){
            ScopedNativeHound.trail((Entity)owner,p,()->stock.call(owner,p,x,y,z));
        }

        @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$exactHoundInertBlockAfterTrail(BlockHitResult hit,CallbackInfo cb){
            var p=(MonsterSpitProjectile)(Object)this;
            if(!ScopedNativeHound.block(p,hit)){p.discard();cb.cancel();}
        }

        @WrapOperation(method="onHitEntity",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/template/subclass/SpittingRangedMonster;spitHit(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$leaseTheStockSpitContact(SpittingRangedMonster body,LivingEntity t,Operation<Void> stock){
            var p=(MonsterSpitProjectile)(Object)this;
            ScopedNativeHound.contact(p,t,()->ScopedNativeBasilisk.spitContact(p,t,()->stock.call(body,t)));
        }
    }

    @Pseudo @Mixin(targets="net.tslat.smartbrainlib.api.core.behaviour.custom.attack.LeapAtTarget",remap=false)
    abstract class Leap {
        @Unique private static final String START="start(Lnet/minecraft/world/entity/Mob;)V";

        @WrapOperation(method=START,require=1,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,ordinal=0,target=
            "Lnet/tslat/smartbrainlib/api/core/behaviour/custom/attack/LeapAtTarget;target:Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$captureRealLeapTarget(LeapAtTarget behaviour,Operation<LivingEntity> stock,
            @Share("aciBasiliskLeapFoe") LocalRef<LivingEntity> target){
            var original=stock.call(behaviour);target.set(original);return original;
        }

        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;setDeltaMovement(DDD)V"))
        private void aci$nativeBasiliskLeapImpulse(Mob a,double x,double y,double z,Operation<Void> stock,
            @Share("aciBasiliskLeapFoe") LocalRef<LivingEntity> target){
            if(ScopedNativeBasilisk.leap(a,target.get(),x,y,z)&&ScopedNativeHound.leap(a,target.get(),x,y,z)&&dev.tensura.aci.ScopedNativeAquaFrog.leap(a,target.get(),x,y,z))stock.call(a,x,y,z);
        }
    }

    @Mixin(value=Entity.class,remap=false)
    abstract class NoSave {
        @Inject(method="saveAsPassenger",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noScopedBasiliskShotSave(CompoundTag nbt,CallbackInfoReturnable<Boolean> cb){
            if(ScopedNativeBasilisk.shot((Entity)(Object)this)||ScopedNativeHound.shot((Entity)(Object)this)||dev.tensura.aci.ScopedNativeAquaFrog.shot((Entity)(Object)this))cb.setReturnValue(false);
        }
    }

    @Mixin(value=MobEffect.class,remap=false)
    abstract class Templates {
        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$noOverwritePetrificationTemplate(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock,
            @Local(argsOnly=true) AttributeMap map){
            return ScopedNativeBasilisk.removeTemplate((MobEffect)(Object)this,map,a,id,()->stock.call(a,id));
        }

        @WrapOperation(method="addAttributeModifiers",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$transientNativePetrificationTemplate(AttributeInstance a,AttributeModifier mod,Operation<Void> stock,
            @Local(argsOnly=true) AttributeMap map){
            ScopedNativeBasilisk.addTemplate((MobEffect)(Object)this,map,a,mod,()->stock.call(a,mod));
        }
    }

    @Mixin(value=MobEffectInstance.class,remap=false)
    interface Hidden extends ScopedNativeBasilisk.Hidden {
        @Override @Accessor("hiddenEffect") MobEffectInstance aci$basiliskHidden();
        @Override @Accessor("hiddenEffect") void aci$basiliskHidden(MobEffectInstance e);
    }

    @Mixin(value=LivingEntity.class,remap=false)
    abstract class Status {
        @Unique private static final String ADD="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z";
        @Unique private static final String FORCE="forceAddEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)V";
        @Unique private static final String PUT="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
        @Unique private static final String ADD_ATTR="Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;I)V";
        @Unique private static final String REMOVE_ATTR="Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V";

        @Inject(method=ADD,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$enterOriginalBasiliskPetrif(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
            var self=(LivingEntity)(Object)this;
            if(!ScopedNativeBasilisk.admissionHead(self,e,source)||!ScopedNativeHound.statusHead(self,e,source)||!dev.tensura.aci.ScopedNativeAquaFrog.statusHead(self,e,source))cb.setReturnValue(false);
        }

        @Inject(method=FORCE,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noForcedPrivatePetrif(MobEffectInstance e,Entity source,CallbackInfo cb){
            if(ScopedNativeBasilisk.scopedOffer(e)||ScopedNativeHound.scopedOffer(e)||dev.tensura.aci.ScopedNativeAquaFrog.scopedOffer(e))cb.cancel();
        }

        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target=PUT))
        private Object aci$nativePetrifCommit(Map<?,?> active,Object type,Object proposed,Operation<Object> stock,
            @Local(argsOnly=true) MobEffectInstance e){
            ScopedNativeBasilisk.verifyMutation((LivingEntity)(Object)this,e);
            return stock.call(active,type,proposed);
        }

        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/effect/MobEffectInstance;update(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$keepForeignPetrifUpdate(MobEffectInstance old,MobEffectInstance e,Operation<Boolean> stock){
            var self=(LivingEntity)(Object)this;
            return ScopedNativeBasilisk.foreignUpdate(self,old,e,()->ScopedNativeHound.statusUpdate(self,old,e,()->dev.tensura.aci.ScopedNativeAquaFrog.statusUpdate(self,old,e,()->stock.call(old,e))));
        }

        @WrapOperation(method=FORCE,require=1,at=@At(value="INVOKE",target=PUT))
        private Object aci$keepForeignForcedPetrif(Map<?,?> active,Object type,Object proposed,Operation<Object> stock,
            @Local(argsOnly=true) MobEffectInstance e){
            var old=stock.call(active,type,proposed);
            if(old instanceof MobEffectInstance effect){
                var self=(LivingEntity)(Object)this;
                ScopedNativeBasilisk.replacedByForce(self,effect,e);
                ScopedNativeHound.statusReplaced(self,effect,e);
                dev.tensura.aci.ScopedNativeAquaFrog.replaced(self,effect,e);
            }
            return old;
        }

        @WrapOperation(method={"onEffectAdded","onEffectUpdated"},require=2,at=@At(value="INVOKE",target=ADD_ATTR))
        private void aci$leaseRealNativePetrifAttrs(MobEffect e,AttributeMap map,int amp,Operation<Void> stock,
            @Local(argsOnly=true) MobEffectInstance instance){
            ScopedNativeBasilisk.addAttributes((LivingEntity)(Object)this,e,map,amp,instance,()->stock.call(e,map,amp));
        }

        @WrapOperation(method="onEffectRemoved",require=1,at=@At(value="INVOKE",target=REMOVE_ATTR))
        private void aci$expireOwnedPetrifTemplates(MobEffect e,AttributeMap map,Operation<Void> stock,
            @Local(argsOnly=true) MobEffectInstance instance){
            ScopedNativeBasilisk.removed((LivingEntity)(Object)this,instance,true,()->stock.call(e,map));
        }

        @WrapOperation(method="onEffectUpdated",require=1,at=@At(value="INVOKE",target=REMOVE_ATTR))
        private void aci$refreshOwnedPetrifTemplates(MobEffect e,AttributeMap map,Operation<Void> stock,
            @Local(argsOnly=true) MobEffectInstance instance){
            ScopedNativeBasilisk.removed((LivingEntity)(Object)this,instance,false,()->stock.call(e,map));
        }

        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/nbt/ListTag;add(Ljava/lang/Object;)Z"))
        private boolean aci$neverSavePrivatePetrif(ListTag list,Object written,Operation<Boolean> stock,@Local MobEffectInstance e){
            var self=(LivingEntity)(Object)this;
            return ScopedNativeBasilisk.saved(self,e)&&ScopedNativeHound.saveStatus(self,e)&&dev.tensura.aci.ScopedNativeAquaFrog.save(self,e)&&stock.call(list,written);
        }
    }
}
