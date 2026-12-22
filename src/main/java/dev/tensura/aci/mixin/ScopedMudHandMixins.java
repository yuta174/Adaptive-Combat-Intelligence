package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedMudHands;
import dev.tensura.aci.ScopedMarionette;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.magic.field.AreaField;
import io.github.manasmods.tensura.entity.magic.field.MudHands;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedMudHandMixins {
    @Mixin(targets=ScopedMudHands.TYPE,remap=false)
    abstract class Skill implements ScopedMudHands.SkillHook {
        @WrapMethod(method="onPressed")
        private void aci$ownedPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedMudHands.pressed(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$ownedHold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
            return ScopedMudHands.held(i,a,ticks,mode,()->stock.call(i,a,ticks,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$ownedRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
            ScopedMudHands.released(i,a,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease"},require=4,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$ownedState(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedMarionette.state(i,()->ScopedMudHands.state(i,()->stock.call(i)));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease"},require=3,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;markDirty()V"))
        private void aci$privateStateNoSync(ManasSkillInstance i,Operation<Void> stock){
            ScopedMarionette.dirty(i,()->ScopedMudHands.dirty(i,()->stock.call(i)));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
        private MagicCircle aci$noFollowPresentationBody(float sz,int life,MagicCircleVariant v,LivingEntity a,CompoundTag tag,float offset,Vec3 pos,ManasSkillInstance i,int m,Pair<Double,Double> pay,Operation<MagicCircle> stock){
            return ScopedMudHands.scoped(a)?null:stock.call(sz,life,v,a,tag,offset,pos,i,m,pay);
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$ownedRay(LivingEntity a,double r,boolean first,boolean second,Operation<LivingEntity> stock){
            return ScopedMudHands.target(a,r,first,second,()->stock.call(a,r,first,second));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/field/AreaField;getLastingField(Lnet/minecraft/world/entity/EntityType;FFIILnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)Lio/github/manasmods/tensura/entity/magic/field/AreaField;"))
        private AreaField aci$nativeBindFactory(EntityType<? extends AreaField> type,float hit,float size,int life,int beat,MobEffectInstance e,Vec3 p,
                              LivingEntity a,ManasSkillInstance i,int m,Pair<Double,Double> charge,Pair<Double,Double> upkeep,int tick,Operation<AreaField> stock){
            return ScopedMudHands.factory(a,i,hit,size,life,beat,e,p,m,charge.getFirst(),charge.getSecond(),upkeep.getFirst(),upkeep.getSecond(),tick)
                ?stock.call(type,hit,size,life,beat,e,p,a,i,m,charge,upkeep,tick):null;
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/MudHands;increaseLife(I)V"))
        private void aci$nativeGrowth(MudHands p,int by,Operation<Void> stock){ScopedMudHands.grow(p,by,()->stock.call(p,by));}
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/MudHands;setTarget(Lnet/minecraft/world/entity/Entity;)V"))
        private void aci$originalBodyTarget(MudHands p,Entity t,Operation<Void> stock){
            ScopedMudHands.attach(p,t,()->stock.call(p,t));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$neverRelocateVictim(LivingEntity t,Vec3 p,Operation<Void> stock){
            ScopedMudHands.initialPose(t,p,()->stock.call(t,p));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
        private void aci$exactPoseSync(LivingEntity t,boolean b,Operation<Void> stock){
            ScopedMudHands.sync(t,b,()->stock.call(t,b));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$nativeOriginalSlow(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
            return ScopedMudHands.slow(t,e,a,()->stock.call(t,e,a));
        }
    }
    @Mixin(value=AreaField.class,remap=false)
    abstract class Factory {
        @WrapOperation(method="getLastingField",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private static CompoundTag aci$nativePrivateFieldId(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedMarionette.state(i,()->ScopedMudHands.state(i,()->stock.call(i)));
        }
        @WrapOperation(method="getLastingField",require=2,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;markDirty()V"))
        private static void aci$noPrivateFieldIdSync(ManasSkillInstance i,Operation<Void> stock){
            ScopedMarionette.dirty(i,()->ScopedMudHands.dirty(i,()->stock.call(i)));
        }
        @WrapOperation(method="getLastingField",require=1,at=@At(value="INVOKE",ordinal=0,
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
        private static boolean aci$oneNativeFee(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
            return ScopedMarionette.factoryDebit(a,ap,mp,true,()->ScopedMudHands.debit(a,ap,mp,true,()->stock.call(a,ap,mp)));
        }
        @WrapOperation(method="getLastingField",require=1,at=@At(value="INVOKE",ordinal=1,
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
        private static boolean aci$noUnownedShapeRefresh(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
            return ScopedMarionette.factoryDebit(a,ap,mp,false,()->ScopedMudHands.debit(a,ap,mp,false,()->stock.call(a,ap,mp)));
        }
        @WrapOperation(method="getLastingField",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$ownedNativeMudInsertion(Level w,Entity p,Operation<Boolean> stock){
            return ScopedMarionette.insert(w,p,()->ScopedMudHands.spawn(w,p,()->stock.call(w,p)));
        }
        @WrapOperation(method="hitTarget",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/field/AreaField;applyEffect(Lnet/minecraft/world/entity/LivingEntity;Z)V"))
        private void aci$onlyOriginalFoe(AreaField field,LivingEntity t,boolean initial,Operation<Void> stock){
            if(ScopedMarionette.contact(field,t)&&ScopedMudHands.contact(field,t))stock.call(field,t,initial);
        }
    }
    @Mixin(value=MudHands.class,remap=false)
    abstract class Body implements ScopedMudHands.BodyHook {
        @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$currentMud(CallbackInfo ci){
            var self=(MudHands)(Object)this;
            if(!ScopedMudHands.tick(self)){self.discard();ci.cancel();}
        }
        @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$noForeignMud(Entity t,CallbackInfoReturnable<Boolean> ci){
            var self=(MudHands)(Object)this;
            if(ScopedMudHands.marked(self)&&(!(t instanceof LivingEntity l)||!ScopedMudHands.contact(self,l)))ci.setReturnValue(false);
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/MudHands;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$exactLoadedNativeFollow(MudHands p,Vec3 pos,Operation<Void> stock){
            ScopedMudHands.follow(p,pos,()->stock.call(p,pos));
        }
    }
    @Mixin(value=TensuraProjectile.class,remap=false)
    abstract class Late {
        @WrapOperation(method="applyMobEffects",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$ownerBoundMud(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill k,int m,Operation<Boolean> stock){
            var p=(TensuraProjectile)(Object)this;
            return ScopedMarionette.slowWrite(p,t,e,a,k,m,()->ScopedMudHands.install(p,t,e,a,k,m,()->stock.call(t,e,a,k,m)));
        }
    }
}
