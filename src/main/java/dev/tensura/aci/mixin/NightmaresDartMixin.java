package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.tensura.aci.NightmaresDarts;
import dev.tensura.aci.NightmaresLances;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets=NightmaresDarts.POISON,remap=false)
public abstract class NightmaresDartMixin {
    @Redirect(method="launchDart",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$track(List<Object> queue,Object dart,ServerLevel level,LivingEntity caster,
                                     DamageSource source,LivingEntity target,int delay,float damage,Vec3 end){
        return NightmaresDarts.admit((NightmaresDarts.DartAccess)dart,level,caster,target,delay)&&queue.add(dart);
    }
    @WrapOperation(method="tickDarts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic$Dart;target()Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$guard(@Coerce Object dart,Operation<LivingEntity> original,
                                         @Share("aci$commit") LocalRef<NightmaresDarts.Commit> current){
        var commit=((NightmaresDarts.DartAccess)dart).aci$commit();
        current.set(commit); // overwrite for every record, including ordinary casts
        var target=original.call(dart);
        return commit==null||commit.allows(target)?target:null;
    }
    @WrapOperation(method="tickDarts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$damage(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original,
                                      @Share("aci$commit") LocalRef<NightmaresDarts.Commit> current,
                                      @Share("aci$damage") LocalBooleanRef effective){
        effective.set(false);
        var commit=current.get();
        // The exact resolved target has already passed the authoritative guard immediately above.
        if(commit==null)return original.call(target,source,damage);
        float before=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        boolean hit=original.call(target,source,damage);
        if(target.getHealth()<before||NightmaresLances.spiritual(target)<spirit||!target.isAlive()){
            effective.set(true);
            commit.outcome(target);
            // Keep the guard for the subsequent status site even if damage changed ownership or killed the target.
        }
        return hit;
    }
    @WrapOperation(method="tickDarts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;poison(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$status(LivingEntity target,LivingEntity caster,Operation<Void> original,
                                   @Share("aci$commit") LocalRef<NightmaresDarts.Commit> current,
                                   @Share("aci$damage") LocalBooleanRef effective){
        var commit=current.get();
        if(commit==null){original.call(target,caster);return;}
        if(!commit.allows(target))return;
        var previous=target.getEffect(MobEffects.POISON);
        int length=previous==null?0:previous.getDuration(),amp=previous==null?-1:previous.getAmplifier();
        original.call(target,caster);
        var now=target.getEffect(MobEffects.POISON);
        if(!effective.get()&&now!=null&&(now.getDuration()>length||now.getAmplifier()>amp))
            commit.outcome(target);
    }
}
