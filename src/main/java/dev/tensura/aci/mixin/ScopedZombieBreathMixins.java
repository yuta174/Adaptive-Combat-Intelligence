package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedZombieBreath;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

public final class ScopedZombieBreathMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",N="Lnet/minecraft/nbt/CompoundTag;",
        HIT="hurtDouble("+E+D+"F"+D+"F)Z";
    @Pseudo @Mixin(targets=ScopedZombieBreath.TYPE,remap=false)
    abstract static class Spell implements ScopedZombieBreath.Woven {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=I+"getOrCreateTag()"+N))
        private CompoundTag aci$privateNativeMarker(ManasSkillInstance i,Operation<CompoundTag> stock,
                ManasSkillInstance pressed,LivingEntity a,int key,int mode){
            return ScopedZombieBreath.privatePressTag(i,a,key,mode,()->stock.call(i));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$exactNativeBill(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedZombieBreath.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;"
            +L+N+"FLnet/minecraft/world/phys/Vec3;"+I+"ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
        private io.github.manasmods.tensura.entity.magic.MagicCircle aci$noLooseCue(float size,int life,
              io.github.manasmods.tensura.entity.variant.MagicCircleVariant variant,LivingEntity a,CompoundTag tag,float alpha,
              net.minecraft.world.phys.Vec3 offset,ManasSkillInstance i,int mode,com.mojang.datafixers.util.Pair<?,?> cost,
              Operation<io.github.manasmods.tensura.entity.magic.MagicCircle> stock){
            return ScopedZombieBreath.circle(a,i)?stock.call(size,life,variant,a,tag,alpha,offset,i,mode,cost):null;
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity("+E+")Z"))
        private boolean aci$oneRealPaidBody(Level w,Entity p,Operation<Boolean> stock){
            return ScopedZombieBreath.place(w,p,()->stock.call(w,p));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.entity.breath.ZombieBreathProjectile",remap=false)
    abstract static class Payload {
        @WrapMethod(method="dealDamage("+E+")Z")
        private boolean aci$bothNativeOutputs(Entity t,Operation<Boolean> stock){
            return ScopedZombieBreath.coreDamage((Entity)(Object)this,t,()->stock.call(t));
        }
        @WrapOperation(method="dealDamage("+E+")Z",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt("+L+E+"F)Z"))
        private boolean aci$onlyTrueOriginalSpirit(LivingEntity t,Entity a,float n,Operation<Boolean> stock){
            return ScopedZombieBreath.necroSpiritual((Entity)(Object)this,t,a,n,()->stock.call(t,a,n));
        }
        @WrapOperation(method="dealDamage("+E+")Z",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/entity/breath/ZombieBreathProjectile;spawnUndead("+L+")V"))
        private void aci$nonlethalBranchOnly(@Coerce Object p,LivingEntity t,Operation<Void> stock){
            if(!ScopedZombieBreath.marked((Entity)p))stock.call(p,t);
        }
    }
    @Mixin(value=TensuraDamageHelper.class,remap=false)
    abstract static class Parts {
        @WrapOperation(method=HIT,require=3,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"))
        private static boolean aci$actualOriginalParts(Entity t,DamageSource raw,float n,Operation<Boolean> stock){
            return ScopedZombieBreath.physical(t,raw,n,()->stock.call(t,raw,n));
        }
        @WrapOperation(method=HIT,require=2,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=E+"invulnerableTime:I"))
        private static void aci$nativeSameContactIframe(Entity t,int n,Operation<Void> stock,
              Entity original,DamageSource one,float raw,DamageSource two,float second){
            if(ScopedZombieBreath.splitIframe(t,n,one,two))stock.call(t,n);
        }
    }
    @Mixin(value=Entity.class,remap=false)
    abstract static class Save {
        @Inject(method="shouldBeSaved",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noPrivateProjectileSave(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci){
            if(ScopedZombieBreath.marked((Entity)(Object)this))ci.setReturnValue(false);
        }
    }
    private ScopedZombieBreathMixins(){}
}
