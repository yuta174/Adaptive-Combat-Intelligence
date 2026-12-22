package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareBodies;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.github.hvnbael.trnightmare.ability.magic.light.AbstractLuminMagic;
import net.minecraft.world.damagesource.DamageSource;

@Pseudo @Mixin(targets=ScopedNightmareBodies.PHOTON_BODY,remap=false)
abstract class ScopedNightmarePhotonShotMixin {
    @WrapOperation(method="fire",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$insertion(ServerLevel w,Entity e,Operation<Boolean> stock,ServerLevel world,LivingEntity a,
        ManasSkillInstance i,AbstractLuminMagic magic,int mode,float hit,Vec3 pos,Vec3 dir,double speed,double reach){
        return w==world&&ScopedNightmareBodies.insert(w,e,a,i,magic,mode,pos,dir,hit,speed,reach,()->stock.call(w,e));
    }
    @WrapMethod(method="strike")
    private void aci$nativeFirstEnemy(ServerLevel w,LivingEntity a,LivingEntity t,Vec3 p,Vec3 dir,Operation<Void> stock){
        if(ScopedNightmareBodies.recipient((Entity)(Object)this,t))stock.call(w,a,t,p,dir);
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource d,float hit,boolean f,Operation<Boolean> stock){
        return ScopedNightmareBodies.damage((Entity)(Object)this,t,d,hit,()->stock.call(t,d,hit,f));
    }
}
