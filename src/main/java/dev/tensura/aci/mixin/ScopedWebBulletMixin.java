package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.StickyThreadPress;
import io.github.manasmods.tensura.entity.projectile.WebBulletProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WebBulletProjectile.class,remap=false)
abstract class ScopedWebBulletMixin extends AbstractArrow implements StickyThreadPress.Carrier {
    @Unique private StickyThreadPress.Mark aci$thread;
    @Unique private boolean aci$orphanThread;
    @Unique private static final String ACI_THREAD_TOMBSTONE="tensura_aci:scoped_sticky_thread";
    ScopedWebBulletMixin(EntityType<? extends AbstractArrow> type,Level level){super(type,level);}
    @Override public StickyThreadPress.Mark aci$threadMark(){return aci$thread;}
    @Override public void aci$threadMark(StickyThreadPress.Mark m){if(aci$thread==null)aci$thread=m;}
    @Override public boolean aci$threadOrphan(){return aci$orphanThread;}
    @Override public boolean shouldBeSaved(){return !StickyThreadPress.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !StickyThreadPress.marked(this)&&super.saveAsPassenger(tag);}
    @Inject(method="addAdditionalSaveData",at=@At("RETURN"))
    private void aci$tag(CompoundTag tag,CallbackInfo ci){if(StickyThreadPress.marked(this))tag.putBoolean(ACI_THREAD_TOMBSTONE,true);}
    @Inject(method="readAdditionalSaveData",at=@At("RETURN"))
    private void aci$restore(CompoundTag tag,CallbackInfo ci){if(tag.getBoolean(ACI_THREAD_TOMBSTONE))aci$orphanThread=true;}
    @Override protected boolean canHitEntity(Entity victim){
        return StickyThreadPress.possibleHit((WebBulletProjectile)(Object)this,victim)&&super.canHitEntity(victim);
    }
    @Override protected ProjectileDeflection hitTargetOrDeflectSelf(HitResult result){
        if(!StickyThreadPress.marked(this))return super.hitTargetOrDeflectSelf(result);
        var shot=(WebBulletProjectile)(Object)this;
        if(!StickyThreadPress.route(shot,result))return ProjectileDeflection.NONE;
        try{return super.hitTargetOrDeflectSelf(result);}finally{StickyThreadPress.routed(shot);}
    }
    @Override protected void onHit(HitResult hit){
        if(!StickyThreadPress.marked(this))super.onHit(hit);
        else if(hit instanceof EntityHitResult entity)onHitEntity(entity);
        // No block callbacks or vibration/terrain effects on the scoped lane.
    }
    @Override protected void checkInsideBlocks(){if(!StickyThreadPress.marked(this))super.checkInsideBlocks();}
    @WrapMethod(method="tick")
    private void aci$tick(Operation<Void> original){StickyThreadPress.tick((WebBulletProjectile)(Object)this,()->original.call());}
    @WrapMethod(method="onHitEntity")
    private void aci$hit(EntityHitResult hit,Operation<Void> original){
        StickyThreadPress.hit((WebBulletProjectile)(Object)this,hit.getEntity(),()->original.call(hit));
    }
    @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true)
    private void aci$noWorldChange(BlockHitResult hit,CallbackInfo ci){
        if(StickyThreadPress.marked(this)){discard();ci.cancel();}
    }
    @Inject(method="placeWeb",at=@At("HEAD"),cancellable=true)
    private void aci$noWeb(Entity source,CallbackInfo ci){if(StickyThreadPress.marked(this))ci.cancel();}
    @WrapOperation(method="onHitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;markHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$retaliation(LivingEntity target,Entity source,Operation<Void> original){
        StickyThreadPress.retaliation((WebBulletProjectile)(Object)this,target,source,()->original.call(target,source));
    }
    @WrapOperation(method="onHitEntity",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$effect(LivingEntity target,MobEffectInstance effect,Entity source,Operation<Boolean> original){
        return StickyThreadPress.effect((WebBulletProjectile)(Object)this,target,effect,source,()->original.call(target,effect,source));
    }
}
