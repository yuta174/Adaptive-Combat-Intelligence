package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedOrpheusStrikes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets=ScopedOrpheusStrikes.CORE,remap=false)
public abstract class ScopedOrpheusDamageMixin {
    @Inject(method="shatter",at=@At("HEAD"),cancellable=true)
    private static void aci$noForeignTensuraBarrier(LivingEntity actor,LivingEntity target,CallbackInfo cb){
        if(ScopedOrpheusStrikes.scoped(actor))cb.cancel();
    }
    @Inject(method="shatterBarriers",at=@At("HEAD"),cancellable=true)
    private static void aci$noWorldBarrier(LivingEntity actor,AABB bounds,CallbackInfo cb){
        if(ScopedOrpheusStrikes.scoped(actor))cb.cancel();
    }
    @Inject(method="strike",at=@At("HEAD"),cancellable=true)
    private static void aci$ordinary(ManasSkillInstance i,LivingEntity a,LivingEntity t,ResourceKey<DamageType> kind,float n,int mode,CallbackInfoReturnable<Boolean> cb){
        if(!ScopedOrpheusStrikes.authorize(a,t,i,kind,n,mode,false))cb.setReturnValue(false);
    }
    @Inject(method="spiritual",at=@At("HEAD"),cancellable=true)
    private static void aci$spiritual(ManasSkillInstance i,LivingEntity a,LivingEntity t,ResourceKey<DamageType> kind,float n,int mode,CallbackInfo cb){
        if(!ScopedOrpheusStrikes.authorize(a,t,i,kind,n,mode,true))cb.cancel();
    }
    @WrapOperation(method="strike",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private static void aci$directFrames(LivingEntity t,int n,Operation<Void> call,ManasSkillInstance i,LivingEntity a,LivingEntity expected){
        ScopedOrpheusStrikes.frames(a,t,n,false,()->call.call(t,n));
    }
    @WrapOperation(method="spiritual",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private static void aci$spiritFrames(LivingEntity t,int n,Operation<Void> call,ManasSkillInstance i,LivingEntity a,LivingEntity expected){
        ScopedOrpheusStrikes.frames(a,t,n,true,()->call.call(t,n));
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$directHit(LivingEntity t,DamageSource d,float n,Operation<Boolean> call,ManasSkillInstance i,LivingEntity a,LivingEntity expected){
        return ScopedOrpheusStrikes.hit(a,t,d,n,false,()->call.call(t,d,n));
    }
    @WrapOperation(method="spiritual",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$directSpiritual(LivingEntity t,Entity source,DamageSource d,float n,Operation<Boolean> call,
                                              ManasSkillInstance i,LivingEntity a,LivingEntity expected){
        return (source==a||!ScopedOrpheusStrikes.scoped(a))&&ScopedOrpheusStrikes.hit(a,t,d,n,true,()->call.call(t,source,d,n));
    }
}
