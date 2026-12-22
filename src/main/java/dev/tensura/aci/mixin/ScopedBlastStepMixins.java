package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareExplosionMagicConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBlastStep;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedBlastStepMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        M="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",W="Lnet/minecraft/server/level/ServerLevel;",
        V="Lnet/minecraft/world/phys/Vec3;",D="Lnet/minecraft/world/damagesource/DamageSource;",
        C="Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareExplosionMagicConfig$BlastStep;",
        B="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/BlastStepMagic;",
        Q="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/BlastStepMagic$Chain;",
        U="Ljava/util/UUID;";
    @Pseudo @Mixin(targets=ScopedBlastStep.TYPE+"$Chain",remap=false)
    abstract static class Row implements ScopedBlastStep.Chain {
        @Accessor("level") public abstract ServerLevel aci$level();
        @Accessor("instance") public abstract ManasSkillInstance aci$instance();
        @Accessor("mode") public abstract int aci$mode();
        @Accessor("started") public abstract long aci$started();
        @Accessor("last") public abstract long aci$last();
        @Accessor("count") public abstract int aci$count();
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract static class Input {
        @WrapMethod(method="onPressed")
        private void aci$authenticAfterNativeRedirect(LivingEntity a,int k,int m,Operation<Void> stock){
            ScopedBlastStep.input(a,(ManasSkillInstance)(Object)this,k,m,()->stock.call(a,k,m));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Instant {
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+M+"II)V"),require=1)
        private void aci$instantDoesNotReserveAHeldKey(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            if(!ScopedBlastStep.omit(a,skill,m))stock.call(a,skill,m,k);
        }
    }
    @Pseudo @Mixin(targets=ScopedBlastStep.TYPE,remap=false)
    abstract static class Provider implements ScopedBlastStep.Hook {
        @Shadow @Final private static Map<UUID,Object> CHAINS;
        @Shadow @Final private static Map<UUID,Long> READY;
        @Shadow @Final private static Map<UUID,Long> SAFE_FALL;
        @Inject(method="<clinit>",at=@At("RETURN"),require=1)
        private static void aci$bindActualProviderStorage(CallbackInfo ci){ScopedBlastStep.bind(CHAINS,READY,SAFE_FALL);}
        @WrapMethod(method="onPressed")
        private void aci$refuseCompetingContinuation(ManasSkillInstance i,LivingEntity a,int k,int m,Operation<Void> stock){
            ScopedBlastStep.body(a,i,k,m,()->stock.call(i,a,k,m));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$oneNativeBillPerFreshPress(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedBlastStep.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=B+"launch("+L+V+C+")V"),require=1)
        private void aci$scopeActualSelfLaunch(LivingEntity a,Vec3 d,NightmareExplosionMagicConfig.BlastStep cfg,Operation<Void> stock){
            ScopedBlastStep.launch(a,d,cfg,()->stock.call(a,d,cfg));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=B+"cone("+W+L+V+"F"+D+C+")V"),require=1)
        private void aci$genuineRearCone(ServerLevel w,LivingEntity a,Vec3 d,float n,DamageSource s,NightmareExplosionMagicConfig.BlastStep cfg,Operation<Void> stock){
            ScopedBlastStep.area(w,a,n,s,cfg,1,()->stock.call(w,a,d,n,s,cfg));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=B+"spin("+W+L+"F"+D+C+"J)V"),require=1)
        private void aci$actualFinishingSpin(ServerLevel w,LivingEntity a,float n,DamageSource s,NightmareExplosionMagicConfig.BlastStep cfg,long seed,Operation<Void> stock){
            ScopedBlastStep.area(w,a,n,s,cfg,2,()->stock.call(w,a,n,s,cfg,seed));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=B+"finish("+U+Q+")V",ordinal=1),require=1)
        private void aci$finishTheStockThirdPress(UUID id,@Coerce Object chain,Operation<Void> stock){
            ScopedBlastStep.finish(id,chain,()->stock.call(id,chain));
        }
        @WrapMethod(method="safeFall")
        private static boolean aci$nativeProtectionForExactLiveCaster(LivingEntity a,Operation<Boolean> stock){
            return ScopedBlastStep.readFall(a,()->stock.call(a));
        }
    }
    @Pseudo @Mixin(targets=ScopedBlastStep.BLASTS,remap=false)
    abstract static class ReuseExplosion {
        @WrapMethod(method="hurt")
        private static boolean aci$lateAuthenticDamage(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedBlastStep.hit(t,d,n,()->stock.call(t,d,n));
        }
        @WrapMethod(method="push")
        private static void aci$keepOriginalNativeResistance(LivingEntity t,Vec3 p,double n,Operation<Void> stock){
            ScopedBlastStep.push(t,p,n,()->stock.call(t,p,n));
        }
    }
}
