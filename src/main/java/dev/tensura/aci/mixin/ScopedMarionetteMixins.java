package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedMarionette;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.DemonMarionetteMagic;
import io.github.manasmods.tensura.entity.magic.field.*;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedMarionetteMixins {
    @Mixin(value=DemonMarionetteMagic.class,remap=false)
    abstract class Skill implements ScopedMarionette.Hook {
        @WrapMethod(method="onPressed")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedMarionette.nativePress(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
            return ScopedMarionette.nativeHold(i,a,ticks,mode,()->stock.call(i,a,ticks,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
            ScopedMarionette.nativeRelease(i,a,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease"},require=5,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$state(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedMarionette.state(i,()->stock.call(i));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease"},require=4,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;markDirty()V"))
        private void aci$privateTags(ManasSkillInstance i,Operation<Void> stock){
            ScopedMarionette.dirty(i,()->stock.call(i));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$nativeTarget(LivingEntity a,double r,boolean first,boolean second,Operation<LivingEntity> stock){
            return ScopedMarionette.selectNative(a,r,first,second,()->stock.call(a,r,first,second));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/field/AreaField;getLastingField(Lnet/minecraft/world/entity/EntityType;FFIILnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)Lio/github/manasmods/tensura/entity/magic/field/AreaField;"))
        private AreaField aci$stockLines(EntityType<? extends AreaField> type,float hit,float size,int life,int beat,MobEffectInstance e,Vec3 p,
                    LivingEntity a,ManasSkillInstance i,int m,Pair<Double,Double> init,Pair<Double,Double> upkeep,int tick,Operation<AreaField> stock){
            return ScopedMarionette.factory(a,i,hit,size,life,beat,e,p,m,init.getFirst(),init.getSecond(),upkeep.getFirst(),upkeep.getSecond(),tick)
                ?stock.call(type,hit,size,life,beat,e,p,a,i,m,init,upkeep,tick):null;
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/field/MarionetteLines;setTarget(Lnet/minecraft/world/entity/Entity;)V"))
        private void aci$boundTarget(MarionetteLines p,Entity t,Operation<Void> stock){
            ScopedMarionette.bind(p,t,()->stock.call(p,t));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$positionUnchanged(LivingEntity t,Vec3 p,Operation<Void> stock){
            ScopedMarionette.samePosition(t,p,()->stock.call(t,p));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
        private void aci$syncUnchanged(LivingEntity t,boolean v,Operation<Void> stock){
            ScopedMarionette.sync(t,v,()->stock.call(t,v));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/MarionetteLines;setAge(I)V"))
        private void aci$exactAge(MarionetteLines p,int n,Operation<Void> stock){ScopedMarionette.resetAge(p,n,()->stock.call(p,n));}
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castTargetedMagicCircle(FILnet/minecraft/world/phys/Vec3;Lio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)V"))
        private void aci$skipCosmeticCircle(float size,int life,Vec3 pos,MagicCircleVariant variant,boolean spin,LivingEntity a,
                    CompoundTag tag,ManasSkillInstance i,int m,Pair<Double,Double> quote,Operation<Void> stock){
            if(!ScopedMarionette.presentation(a))stock.call(size,life,pos,variant,spin,a,tag,i,m,quote);
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/ability/magic/aspectual/mental/DominateMagic;dominate(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/entity/LivingEntity;DI)V"))
        private void aci$onePaidControl(ManasSkillInstance i,LivingEntity a,int m,LivingEntity t,double ep,int d,Operation<Void> stock){
            ScopedMarionette.nativeDominate(i,a,m,t,ep,d,()->stock.call(i,a,m,t,ep,d));
        }
    }
    @Mixin(value=MarionetteLines.class,remap=false)
    abstract class Body {
        @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$retireForeignCarrier(CallbackInfo ci){
            var self=(MarionetteLines)(Object)this;
            if(!ScopedMarionette.tick(self)){self.discard();ci.cancel();}
        }
        @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$originalOnly(Entity t,CallbackInfoReturnable<Boolean> ci){
            var self=(MarionetteLines)(Object)this;
            if(ScopedMarionette.marked(self)&&(!(t instanceof LivingEntity l)||!ScopedMarionette.contact(self,l)))ci.setReturnValue(false);
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/MarionetteLines;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$nativeFollow(MarionetteLines p,Vec3 to,Operation<Void> stock){
            ScopedMarionette.follow(p,to,()->stock.call(p,to));
        }
    }
}
