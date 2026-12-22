package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBenediction;
import dev.tensura.aci.ScopedTriskelionPurification;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedBenediction.TYPE,remap=false)
abstract class ScopedBenedictionMixin implements ScopedBenediction.Hook {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String GRACE="Lcom/github/hvnbael/trnightmare/ability/skill/unique/triskelion/TriskelionGrace;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    @WrapMethod(method="purification")
    private void aci$purify(ManasSkillInstance i,LivingEntity a,ServerLevel w,Operation<Void> stock){
        ScopedTriskelionPurification.enter(i,a,w,()->stock.call(i,a,w));
    }
    @WrapOperation(method="purification",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
    private boolean aci$purifyFee(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedTriskelionPurification.debit(a,ap,mp,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="purification",require=1,at=@At(value="INVOKE",target=
        "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$originalOnly(ServerLevel w,Class<T> k,AABB bounds,Predicate<? super T> predicate,Operation<List<T>> stock){
        return ScopedTriskelionPurification.roster(w,k,bounds,predicate,q->stock.call(w,k,bounds,q));
    }
    @WrapOperation(method="purification",require=1,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private void aci$purifyIframe(LivingEntity t,int value,Operation<Void> stock){
        if(ScopedTriskelionPurification.reset(t,value))stock.call(t,value);
    }
    @WrapOperation(method="purification",require=1,at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
    private boolean aci$purifyDamage(LivingEntity t,DamageSource d,float amt,Operation<Boolean> stock){
        return ScopedTriskelionPurification.damage(t,d,amt,()->stock.call(t,d,amt));
    }
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int n,int m,Operation<Boolean> stock){
        return ScopedBenediction.held(i,a,n,m,()->stock.call(i,a,n,m));
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int n,int k,int m,Operation<Void> stock){
        ScopedBenediction.ended(i,a,n,k,m,()->stock.call(i,a,n,k,m));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
    private LivingEntity aci$who(LivingEntity a,double range,boolean allies,Operation<LivingEntity> stock){
        return ScopedBenediction.selectNative(a,range,allies,()->stock.call(a,range,allies));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
    private boolean aci$fee(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedBenediction.debit(a,ap,mp,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=GRACE+"heal("+L+"D)V"))
    private void aci$heal(LivingEntity t,double shares,Operation<Void> stock){
        ScopedBenediction.heal(t,shares,()->stock.call(t,shares));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=GRACE+"cleanse("+L+")I"))
    private int aci$nobodyElse(LivingEntity t,Operation<Integer> stock){
        return ScopedBenediction.cleanse(t,()->stock.call(t));
    }
}

