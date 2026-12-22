package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChainExplosion;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.magic.aspectual.explosion.ChainExplosionMagic;
import io.github.manasmods.tensura.entity.magic.misc.MagicLandmineEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedChainExplosionMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String E="Lnet/minecraft/world/entity/Entity;";
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String V="Lnet/minecraft/world/phys/Vec3;";
    String D="Lnet/minecraft/world/damagesource/DamageSource;";
    String M="Lio/github/manasmods/tensura/entity/magic/misc/MagicLandmineEntity;";
    String S="spreadExplosion("+I+L+"I"+V+")V";
    String ADD="Lnet/minecraft/world/level/Level;addFreshEntity("+E+")Z";

    @Pseudo @Mixin(targets=ScopedChainExplosion.TYPE,remap=false)
    abstract class Input implements ScopedChainExplosion.Woven{
        @WrapMethod(method="onPressed("+I+L+"II)V")
        private void aci$nativeChainPress(ManasSkillInstance i,LivingEntity a,int key,int m,Operation<Void> stock){
            ScopedChainExplosion.nativeInput(i,a,key,m,-1,()->stock.call(i,a,key,m));
        }
        @WrapMethod(method="onRelease("+I+L+"III)V")
        private void aci$nativeChainRelease(ManasSkillInstance i,LivingEntity a,int n,int key,int m,Operation<Void> stock){
            ScopedChainExplosion.nativeInput(i,a,key,m,n,()->stock.call(i,a,n,key,m));
        }
        @WrapOperation(method={"onPressed","onRelease"},require=2,at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$privateThreeNativeCenters(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedChainExplosion.tag(i,()->stock.call(i));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZZ)"+L))
        private LivingEntity aci$exactNativeAnchor(LivingEntity a,double d,boolean one,boolean two,Operation<LivingEntity> stock){
            return ScopedChainExplosion.nativeTarget(a,d,one,two,()->stock.call(a,d,one,two));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$onceRealChainFee(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedChainExplosion.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/ability/magic/aspectual/explosion/ChainExplosionMagic;"+S))
        private void aci$oneNativeSpread(ChainExplosionMagic self,ManasSkillInstance i,LivingEntity a,int m,Vec3 p,Operation<Void> stock){
            ScopedChainExplosion.spread(i,a,m,p,()->stock.call(self,i,a,m,p));
        }
        @WrapOperation(method=S,require=2,at=@At(value="INVOKE",target=ADD))
        private boolean aci$actualFieldAndBothTrueMines(Level w,Entity r,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedChainExplosion.batchInsert(w,r,i,a,()->stock.call(w,r));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Store{
        private static final String READ="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;";
        private static final String PRESS="startHoldSkill("+I+"II)Z";
        private static final String RELEASE="handleSkillRelease("+I+"IIZ)V";
        @WrapMethod(method=PRESS)
        private boolean aci$chainOriginalPress(ManasSkillInstance i,int key,int m,Operation<Boolean> stock){
            return ScopedChainExplosion.pressDispatch(i,((SkillStorage)(Object)this).getOwner(),key,m,()->stock.call(i,key,m));
        }
        @WrapMethod(method=RELEASE)
        private void aci$chainOriginalRelease(ManasSkillInstance i,int key,int m,boolean skip,Operation<Void> stock){
            ScopedChainExplosion.releaseDispatch(i,((SkillStorage)(Object)this).getOwner(),key,m,skip,()->stock.call(i,key,m,skip));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=READ))
        private Object aci$chainExactActivationSelection(Changeable<?> value,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedChainExplosion.selection(requested,((SkillStorage)(Object)this).getOwner(),stock.call(value),true);
        }
        @WrapOperation(method=RELEASE,require=1,at=@At(value="INVOKE",target=READ,ordinal=0))
        private Object aci$chainExactReleaseSelection(Changeable<?> value,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedChainExplosion.selection(requested,((SkillStorage)(Object)this).getOwner(),stock.call(value),false);
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.magic.misc.MagicLandmineEntity",remap=false)
    abstract class Mine implements ScopedChainExplosion.MineHook{
        @WrapMethod(method="tick()V")
        private void aci$exactOwnedRealMineClock(Operation<Void> stock){
            ScopedChainExplosion.mineTick((MagicLandmineEntity)(Object)this,stock::call);
        }
        @WrapMethod(method="hurt("+D+"F)Z")
        private boolean aci$noForeignPrematureChainTrip(DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedChainExplosion.mineHurt((MagicLandmineEntity)(Object)this,d,()->stock.call(d,raw));
        }
        @WrapOperation(method="tick()V",require=1,at=@At(value="INVOKE",target=M+"trigger()V"))
        private void aci$observeActualZeroCountdown(MagicLandmineEntity mine,Operation<Void> stock){
            ScopedChainExplosion.mineTimer(mine,()->stock.call(mine));
        }
        @WrapMethod(method="trigger(DDD)V")
        private void aci$onlyExactObservedTickMayTrigger(double x,double y,double z,Operation<Void> stock){
            ScopedChainExplosion.mineTrigger((MagicLandmineEntity)(Object)this,x,y,z,()->stock.call(x,y,z));
        }
        @WrapOperation(method="trigger(DDD)V",require=1,at=@At(value="INVOKE",target=ADD,ordinal=1))
        private boolean aci$genuineDelayedFullNativeField(Level w,Entity e,Operation<Boolean> stock){
            return ScopedChainExplosion.mineSpawn((MagicLandmineEntity)(Object)this,w,e,()->stock.call(w,e));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
    abstract class Damage {
        private static final String COMBO="hurtDouble("+E+D+"F"+D+"F)Z";
        @WrapMethod(method=COMBO)
        private static boolean aci$closedChainPair(Entity t,DamageSource a,float d0,DamageSource b,float d1,Operation<Boolean> stock){
            return ScopedChainExplosion.compound(t,a,d0,b,d1,()->stock.call(t,a,d0,b,d1));
        }
        @WrapOperation(method=COMBO,require=3,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"))
        private static boolean aci$originalChainHitCommit(Entity t,DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedChainExplosion.damage(t,d,raw,()->stock.call(t,d,raw));
        }
    }
}
