package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.tensura.aci.NightmaresFloors;
import dev.tensura.aci.NightmaresLances;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER,remap=false)
public abstract class NightmaresFloorMixin {
    @Unique
    private static final ThreadLocal<DamageSource> aci$floorSource=new ThreadLocal<>();

    @WrapMethod(method="tickFloors")
    private static void aci$scopeFloor(MinecraftServer server,Operation<Void> original){
        DamageSource previous=aci$floorSource.get();
        aci$floorSource.remove();
        try{original.call(server);}
        finally{if(previous==null)aci$floorSource.remove();else aci$floorSource.set(previous);}
    }

    // This is the sole native center() read in the effect loop, before any targets are enumerated.
    @Redirect(method="tickFloors",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic$Floor;center()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$bindFloorSource(@Coerce Object floor){
        var data=(NightmaresFloorAccess)floor;
        aci$floorSource.set(data.aci$floorSource());
        return data.aci$floorCenter();
    }
    @Inject(method="startFloor",at=@At("HEAD"))
    private static void aci$rememberFloor(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,Vec3 point,int duration,CallbackInfo ci){
        NightmaresFloors.observeStart(caster,source);
    }

    @Inject(method="lambda$tickFloors$3",at=@At("HEAD"),cancellable=true)
    private static void aci$guardFloor(@Coerce Object floor,LivingEntity target,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresFloors.allowed(((NightmaresFloorAccess)floor).aci$floorSource(),target))cir.setReturnValue(false);
    }

    @WrapOperation(method="tickFloors",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$observeSlow(LivingEntity target,MobEffectInstance effect,Entity caster,Operation<Boolean> original){
        boolean result=original.call(target,effect,caster);
        DamageSource source=aci$floorSource.get();
        if(source!=null)NightmaresFloors.observedControl(source,target,result);
        return result;
    }

    @WrapOperation(method="tickFloors",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$observeDamage(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original){
        if(!NightmaresFloors.tracked(source))return original.call(target,source,damage);
        float health=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        boolean result=original.call(target,source,damage);
        NightmaresFloors.observedControl(source,target,target.getHealth()<health||NightmaresLances.spiritual(target)<spirit||!target.isAlive());
        return result;
    }
}
