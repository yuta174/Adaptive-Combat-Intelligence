package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBattlewillMotion;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedBattlewillMotionMixins {
    private static final String INPUT="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String LIVING="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String PAYMENT="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+LIVING+INPUT+"I)Z";
    private static final String TARGET="Lcom/github/hvnbael/trnightmare/ability/battlewill/BattlewillHelper;getTarget("+LIVING+"D)"+LIVING;
    private static final String IFRAMES=LIVING+"invulnerableTime:I";
    private static final String HURT=LIVING+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z";
    private static final String COOLDOWN=INPUT+"setCoolDown(II)V";
    private static final String DEST=LIVING+"teleportTo(DDD)V";
    private static final String SNAPSHOT=INPUT+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;";

    @Pseudo @Mixin(targets=ScopedBattlewillMotion.VORTEX_TYPE,remap=false)
    abstract static class Vortex implements ScopedBattlewillMotion.Hook {
        @WrapMethod(method="onPressed")
        private void aci$nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedBattlewillMotion.pressBody(a,i,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=PAYMENT))
        private boolean aci$native400Aura(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedBattlewillMotion.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=TARGET))
        private LivingEntity aci$actualOriginal(LivingEntity a,double range,Operation<LivingEntity> stock){
            return ScopedBattlewillMotion.target(a,range,()->stock.call(a,range));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/battlewill/BattlewillHelper;pullTargetToCaster("+LIVING+LIVING+")V"))
        private void aci$nativePull(LivingEntity a,LivingEntity t,Operation<Void> stock){ScopedBattlewillMotion.pull(a,t,()->stock.call(a,t));}
        @WrapOperation(method="onPressed",require=1,at=@At(value="FIELD",target=IFRAMES,opcode=Opcodes.PUTFIELD))
        private void aci$beforeHit(LivingEntity t,int n,Operation<Void> stock){ScopedBattlewillMotion.clearFrame(t,n,x->stock.call(t,x));}
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=HURT))
        private boolean aci$nativeHit(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedBattlewillMotion.damage(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=COOLDOWN))
        private void aci$nativeCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock){
            ScopedBattlewillMotion.nativeCooldown(i,cd,mode,()->stock.call(i,cd,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedBattlewillMotion.SPIRAL_TYPE,remap=false)
    abstract static class Spiral implements ScopedBattlewillMotion.Hook {
        @WrapMethod(method="onPressed")
        private void aci$nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedBattlewillMotion.pressBody(a,i,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$nativeHeld(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedBattlewillMotion.held(a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$nativeRelease(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedBattlewillMotion.releaseBody(a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease"},require=4,at=@At(value="INVOKE",target=SNAPSHOT))
        private CompoundTag aci$ownedPower(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedBattlewillMotion.state(i,()->stock.call(i));
        }
        @WrapOperation(method="clearCharge",require=1,at=@At(value="INVOKE",target=SNAPSHOT))
        private static CompoundTag aci$ownedClear(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedBattlewillMotion.state(i,()->stock.call(i));
        }
        @WrapOperation(method={"onHeld","onRelease"},require=2,at=@At(value="INVOKE",target=PAYMENT))
        private boolean aci$nativeTwoFees(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedBattlewillMotion.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=TARGET))
        private LivingEntity aci$actualOriginal(LivingEntity a,double range,Operation<LivingEntity> stock){
            return ScopedBattlewillMotion.target(a,range,()->stock.call(a,range));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=DEST))
        private void aci$nativeCasterStep(LivingEntity mover,double x,double y,double z,Operation<Void> stock){
            ScopedBattlewillMotion.move(mover,x,y,z,()->stock.call(mover,x,y,z));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="FIELD",target=IFRAMES,opcode=Opcodes.PUTFIELD))
        private void aci$beforeHit(LivingEntity t,int n,Operation<Void> stock){ScopedBattlewillMotion.clearFrame(t,n,x->stock.call(t,x));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=HURT))
        private boolean aci$nativeHit(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedBattlewillMotion.damage(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=COOLDOWN))
        private void aci$nativeCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock){
            ScopedBattlewillMotion.nativeCooldown(i,cd,mode,()->stock.call(i,cd,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedBattlewillMotion.HELPER,remap=false)
    abstract static class Pull {
        @WrapOperation(method="pullTargetToCaster",require=1,at=@At(value="INVOKE",target=LIVING+"setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
        private static void aci$nativeVictimZero(LivingEntity mover,Vec3 v,Operation<Void> stock){
            ScopedBattlewillMotion.zeroVelocity(mover,v,()->stock.call(mover,v));
        }
        @WrapOperation(method="pullTargetToCaster",require=1,at=@At(value="INVOKE",target=DEST))
        private static void aci$nativeVictimStep(LivingEntity mover,double x,double y,double z,Operation<Void> stock){
            ScopedBattlewillMotion.move(mover,x,y,z,()->stock.call(mover,x,y,z));
        }
    }

    private ScopedBattlewillMotionMixins(){}
}
