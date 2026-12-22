package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeAuraVolleys;
import io.github.manasmods.tensura.entity.projectile.magic.AuraBulletProjectile;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=AuraBulletProjectile.class,remap=false)
abstract class ScopedExplosiveAuraBodyMixin {
    @Inject(method="shakeScreenOnExplosion",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noScopedCameraShake(CallbackInfo ci){if(ScopedNativeAuraVolleys.marked((AuraBulletProjectile)(Object)this))ci.cancel();}
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/level/Explosion;"))
    private Explosion aci$originalExplosion(Level w,Entity source,DamageSource d,ExplosionDamageCalculator calc,
                                           double x,double y,double z,float r,boolean fire,Level.ExplosionInteraction mode,
                                           ParticleOptions small,ParticleOptions large,Holder<SoundEvent> sound,Operation<Explosion> stock){
        return ScopedNativeAuraVolleys.detonate((AuraBulletProjectile)(Object)this,w,source,d,new Vec3(x,y,z),r,fire,
            actual->stock.call(w,source,d,calc,x,y,z,r,fire,actual,small,large,sound),mode);
    }
}
