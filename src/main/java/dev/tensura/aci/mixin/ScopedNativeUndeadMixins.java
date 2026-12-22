package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeSummons;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CreateUndeadMagic;
import io.github.manasmods.tensura.entity.human.undead.UndeadHumanoidEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedNativeUndeadMixins {
    String I=ScopedNativeSummonCastMixins.I,L=ScopedNativeSummonCastMixins.L,E=ScopedNativeSummonCastMixins.E,V=ScopedNativeSummonCastMixins.V;
    String M="Lnet/minecraft/world/entity/Mob;";
    String C="Lio/github/manasmods/tensura/ability/magic/spiritual/necromancy/CreateUndeadMagic;";
    String U="Lio/github/manasmods/tensura/entity/human/undead/UndeadHumanoidEntity;";
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CreateLesserUndeadMagic",remap=false)
    abstract class Lesser implements ScopedNativeSummons.Woven {}
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CreateGreaterUndeadMagic",remap=false)
    abstract class Greater implements ScopedNativeSummons.Woven {
        @WrapOperation(method="addAdditionalSummonData("+I+L+U+"I)V",require=1,at=@At(value="INVOKE",ordinal=0,
            target=U+"addFakeItem(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"))
        private void aci$nativeTemporarySword(UndeadHumanoidEntity p,EquipmentSlot slot,ItemStack sword,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a,UndeadHumanoidEntity summoned,int mode){
            ScopedNativeSummons.undeadSword(p,slot,sword,i,a,summoned,mode,()->stock.call(p,slot,sword));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.magic.spiritual.necromancy.CreateUndeadMagic",remap=false)
    abstract class Cast {
        @WrapOperation(method={"startSummoning","onHeld"},require=2,at=@At(value="INVOKE",
            target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$ownedChantTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNativeSummons.tag(i,()->stock.call(i));
        }
        @WrapOperation(method="removeFailedSummon",require=1,at=@At(value="INVOKE",target=I+"getTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$ownedCloseTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNativeSummons.tag(i,()->stock.call(i));
        }
        @WrapOperation(method="startSummoning",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;"+E+"Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
        private BlockHitResult aci$stockGround(Level w,Entity actor,ClipContext.Fluid fluid,double reach,Operation<BlockHitResult> stock,
                ManasSkillInstance i){
            return ScopedNativeSummons.nativePoint(w,actor,fluid,reach,i,()->stock.call(w,actor,fluid,reach));
        }
        @WrapOperation(method="startSummoning",require=1,at=@At(value="INVOKE",target=I+"markDirty()V"))
        private void aci$stockPlan(ManasSkillInstance i,Operation<Void> stock){
            ScopedNativeSummons.markPlan(i,()->stock.call(i));
        }
        @WrapOperation(method={"startSummoning","onHeld","removeFailedSummon"},require=3,at=@At(value="INVOKE",
            target=C+"getSpawnNumber("+I+L+"I)I"))
        private int aci$requireNativeCount(CreateUndeadMagic spell,ManasSkillInstance i,LivingEntity a,int mode,Operation<Integer> stock){
            return ScopedNativeSummons.undeadCount(i,a,mode,stock.call(spell,i,a,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=C+"summonMagicCircle("+I+L+V+"II)V"))
        private void aci$noIndependentPaymentCarrier(CreateUndeadMagic spell,ManasSkillInstance i,LivingEntity a,Vec3 p,int n,int mode,Operation<Void> stock){
            if(ScopedNativeSummons.showCircle(a))stock.call(spell,i,a,p,n,mode);
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target=E+"setPos("+V+")V"))
        private void aci$stockRise(Entity e,Vec3 p,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedNativeSummons.rise(e,p,i,a,()->stock.call(e,p));
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target=M+"setNoAi(Z)V"))
        private void aci$activatePaidBody(Mob p,boolean noAI,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedNativeSummons.activateBody(p,noAI,i,a,()->stock.call(p,noAI));
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target=C+"onPostSummon("+I+L+M+"I)V"))
        private void aci$nativeAfterSummon(CreateUndeadMagic spell,ManasSkillInstance i,LivingEntity a,Mob p,int mode,Operation<Void> stock){
            ScopedNativeSummons.undeadPost(i,a,p,mode,()->stock.call(spell,i,a,p,mode));
        }
        @WrapOperation(method="callForthSummon",require=1,at=@At(value="INVOKE",target=I+"setCoolDowns(I)V"))
        private void aci$nativeCooldown(ManasSkillInstance i,int seconds,Operation<Void> stock){
            ScopedNativeSummons.nativeCooldown(i,seconds,()->stock.call(i,seconds));
        }
        @WrapOperation(method="removeFailedSummon",require=1,at=@At(value="INVOKE",target=E+"discard()V"))
        private void aci$removeOnlyOwnedFailure(Entity p,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedNativeSummons.undeadFailure(i,a,p,()->stock.call(p));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.human.undead.UndeadHumanoidEntity",remap=false)
    abstract class Body {
        @Inject(method={"aiStep()V","customServerAiStep()V"},at=@At("HEAD"),cancellable=true,require=2)
        private void aci$validNativeBody(CallbackInfo cb){
            var p=(TamableAnimal)(Object)this;
            if(ScopedNativeSummons.markedUndead(p)&&!ScopedNativeSummons.bodyTick(p))cb.cancel();
        }
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z",require=1,at=@At(value="INVOKE",target=E+"igniteForSeconds(F)V"))
        private void aci$refuseLateForeignBurn(Entity target,float duration,Operation<Void> stock){
            var p=(Entity)(Object)this;
            if(!ScopedNativeSummons.markedUndead(p)||target instanceof LivingEntity t&&ScopedNativeSummons.liveContact(p,t))
                stock.call(target,duration);
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.PlayerLikeEntity",remap=false)
    abstract class Pickup {
        @Inject(method="pickUpItem(Lnet/minecraft/world/entity/item/ItemEntity;)V",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noBorrowedItems(ItemEntity item,CallbackInfo cb){
            if(ScopedNativeSummons.markedUndead((Entity)(Object)this))cb.cancel();
        }
    }
    @Pseudo @Mixin(targets="net.tslat.smartbrainlib.api.core.behaviour.custom.move.InteractWithDoor",remap=false)
    abstract class Door {
        @Inject(method="checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;"+L+")Z",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$scopedDoorAdmission(ServerLevel w,LivingEntity p,CallbackInfoReturnable<Boolean> cb){
            if(ScopedNativeSummons.markedUndead(p))cb.setReturnValue(false);
        }
        @Inject(method="tick("+L+")V",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$scopedDoorEgress(LivingEntity p,CallbackInfo cb){
            if(ScopedNativeSummons.markedUndead(p))cb.cancel();
        }
    }
}
