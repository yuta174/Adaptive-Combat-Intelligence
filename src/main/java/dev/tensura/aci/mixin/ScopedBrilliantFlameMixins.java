package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.fire.BrilliantFlameMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBrilliantFlame;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedBrilliantFlameMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",W="Lnet/minecraft/server/level/ServerLevel;",
        A="Lnet/minecraft/world/phys/AABB;",P="Ljava/util/function/Predicate;",D="Lnet/minecraft/world/damagesource/DamageSource;",
        F="Lcom/github/hvnbael/trnightmare/ability/magic/fire/BrilliantFlameMagic;",
        B="Lcom/github/hvnbael/trnightmare/ability/magic/fire/BrilliantFlameMagic$Flame;";
    @Pseudo @Mixin(targets=ScopedBrilliantFlame.TYPE+"$Flame",remap=false)
    abstract static class Row implements ScopedBrilliantFlame.Flame {}
    @Pseudo @Mixin(targets=ScopedBrilliantFlame.TYPE,remap=false)
    abstract static class Spell implements ScopedBrilliantFlame.Hook {
        @WrapMethod(method="onHeld")
        private boolean aci$genuinelyHeldProvider(ManasSkillInstance i,LivingEntity a,int age,int m,Operation<Boolean> stock){
            return ScopedBrilliantFlame.body(i,a,age,m,()->stock.call(i,a,age,m));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$actualOneTimeBill(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedBrilliantFlame.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target=F+"release("+W+L+I+"IZ)V"),require=1)
        private void aci$keepActualNormalBurst(BrilliantFlameMagic spell,ServerLevel w,LivingEntity a,ManasSkillInstance i,int m,boolean sneak,Operation<Void> stock){
            ScopedBrilliantFlame.cast(w,a,i,m,sneak,()->stock.call(spell,w,a,i,m,sneak));
        }
        @WrapOperation(method="release",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=1)
        private void aci$exactSacrificeTimerWrite(LivingEntity a,int n,Operation<Void> stock){
            if(ScopedBrilliantFlame.selfReset(a,n))stock.call(a,n);
        }
        @WrapOperation(method="release",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private boolean aci$actualCasterHealthSacrifice(LivingEntity a,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedBrilliantFlame.selfHurt(a,d,n,()->stock.call(a,d,n));
        }
        @WrapOperation(method="release",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private boolean aci$exactNativeQueuedBurst(List<?> list,Object r,Operation<Boolean> stock){
            return ScopedBrilliantFlame.enqueue(list,r,()->stock.call(list,r));
        }
        @WrapOperation(method="tickAll",at=@At(value="INVOKE",target=F+"detonate("+B+")V"),require=1)
        private static void aci$actualDueNativeBurst(@Coerce Object r,Operation<Void> stock){
            ScopedBrilliantFlame.detonate(r,()->stock.call(r));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=W+"getEntitiesOfClass(Ljava/lang/Class;"+A+P+")Ljava/util/List;"),require=1)
        private static <T extends LivingEntity> List<T> aci$onlyIfNativeSphereOwnsOriginal(ServerLevel w,Class<T> c,AABB b,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedBrilliantFlame.roster(w,c,b,()->stock.call(w,c,b,p));
        }
        @WrapOperation(method="detonate",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=L+"invulnerableTime:I"),require=1)
        private static void aci$exactOriginalIframeWrite(LivingEntity t,int n,Operation<Void> stock){
            if(ScopedBrilliantFlame.targetReset(t,n))stock.call(t,n);
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private static boolean aci$realPaidOriginalBurst(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedBrilliantFlame.targetHurt(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="detonate",at=@At(value="INVOKE",target=L+"igniteForSeconds(F)V"),require=1)
        private static void aci$fullOriginalNativeBurn(LivingEntity t,float n,Operation<Void> stock){
            ScopedBrilliantFlame.ignite(t,n,()->stock.call(t,n));
        }
    }
}
