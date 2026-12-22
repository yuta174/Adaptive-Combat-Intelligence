package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeSummons;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.summon.SummoningMagic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedNativeSummonCastMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String E="Lnet/minecraft/world/entity/Entity;";
    String V="Lnet/minecraft/world/phys/Vec3;";
    @Pseudo @Mixin(targets=ScopedNativeSummons.PEGASUS,remap=false)
    abstract class PegasusAnchor implements ScopedNativeSummons.Woven {}
    @Pseudo @Mixin(targets=ScopedNativeSummons.BASILISK_SKILL,remap=false)
    abstract class BasiliskAnchor implements ScopedNativeSummons.Woven {}
    @Pseudo @Mixin(targets=ScopedNativeSummons.AQUA_FROG_SKILL,remap=false)
    abstract class AquaFrogAnchor implements ScopedNativeSummons.Woven {}
    @Pseudo @Mixin(targets=ScopedNativeSummons.HOUND_SKILL,remap=false)
    abstract class HoundAnchor implements ScopedNativeSummons.Woven {}
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.magic.summon.SummoningMagic",remap=false)
    abstract class Held {
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$ownedChantTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNativeSummons.tag(i,()->stock.call(i));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/ability/magic/summon/SummoningMagic;summonMagicCircle("+I+L+V+"II)V"))
        private void aci$noIndependentCircle(SummoningMagic spell,ManasSkillInstance i,LivingEntity a,Vec3 p,int n,int mode,Operation<Void> stock){
            if(ScopedNativeSummons.showCircle(a))stock.call(spell,i,a,p,n,mode);
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.magic.summon.ISummoning",remap=false)
    interface Routine {
        @WrapOperation(method="removeSummon",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$exactNativeFrogExpiry(LivingEntity t,net.minecraft.world.damagesource.DamageSource d,float n,Operation<Boolean> stock){
            return dev.tensura.aci.ScopedNativeAquaFrog.nativeSummonEnd(t,d,n,()->stock.call(t,d,n));
        }
        @WrapOperation(method={"startSummoning","createSummon"},require=2,at=@At(value="INVOKE",
            target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$practiceCastTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNativeSummons.tag(i,()->stock.call(i));
        }
        @WrapOperation(method="removeFailedSummon",require=1,at=@At(value="INVOKE",target=I+"getTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$exactNativeCloseTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNativeSummons.tag(i,()->stock.call(i));
        }
        @WrapOperation(method="startSummoning",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;"+E+"Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
        private BlockHitResult aci$unchangedRealFloor(Level w,Entity actor,ClipContext.Fluid fluid,double reach,Operation<BlockHitResult> stock,
                                                     ManasSkillInstance i){
            return ScopedNativeSummons.nativePoint(w,actor,fluid,reach,i,()->stock.call(w,actor,fluid,reach));
        }
        @WrapOperation(method="startSummoning",require=1,at=@At(value="INVOKE",target=I+"markDirty()V"))
        private void aci$observeRealPreparedPoint(ManasSkillInstance i,Operation<Void> stock){
            ScopedNativeSummons.markPlan(i,()->stock.call(i));
        }
        @WrapOperation(method="createSummon",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity("+E+")Z"))
        private boolean aci$oneExactStockPegasus(Level w,Entity e,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity actor){
            return ScopedNativeSummons.inserted(w,e,i,actor,()->stock.call(w,e));
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target=E+"setPos("+V+")V"))
        private void aci$stockRise(Entity e,Vec3 p,Operation<Void> stock,ManasSkillInstance i,LivingEntity actor){
            ScopedNativeSummons.rise(e,p,i,actor,()->stock.call(e,p));
        }
        @WrapOperation(method="isSummoningRequirementFulfilled",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$actualNativeSummonFee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedNativeSummons.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;setNoAi(Z)V"))
        private void aci$onlyCommittedBody(Mob m,boolean noAI,Operation<Void> stock,ManasSkillInstance i,LivingEntity actor){
            ScopedNativeSummons.activateBody(m,noAI,i,actor,()->stock.call(m,noAI));
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target=I+"setCoolDowns(I)V"))
        private void aci$naturalSummonCooldown(ManasSkillInstance i,int seconds,Operation<Void> stock){
            ScopedNativeSummons.nativeCooldown(i,seconds,()->stock.call(i,seconds));
        }
    }
}
