package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedExplosionField;
import dev.tensura.aci.ScopedChainExplosion;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.magic.field.MagicExplosion;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public interface ScopedNativeExplosionFieldMixins {
    @Pseudo @Mixin(targets=ScopedExplosionField.SKILL,remap=false)
    abstract class Input implements ScopedExplosionField.SkillHook{
        @WrapMethod(method="onPressed")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedExplosionField.nativePress(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int t,int mode,Operation<Boolean> stock){
            return ScopedExplosionField.nativeHold(i,a,t,mode,()->stock.call(i,a,t,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int t,int key,int mode,Operation<Void> stock){
            ScopedExplosionField.nativeRelease(i,a,t,key,mode,()->stock.call(i,a,t,key,mode));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease","resetData"},require=10,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$privateActualNativePower(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedExplosionField.state(i,()->stock.call(i));
        }
        @WrapOperation(method={"onPressed","onHeld","resetData"},require=6,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;markDirty()V"))
        private void aci$ephemeralNativeCoordinateData(ManasSkillInstance i,Operation<Void> stock){ScopedExplosionField.dirty(i,()->stock.call(i));}
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$originalNativeRay(LivingEntity a,double d,boolean first,boolean second,Operation<LivingEntity> stock){
            return ScopedExplosionField.target(a,d,first,second,()->stock.call(a,d,first,second));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/magic/ExplosionCircle;castMagicCircle(FFILnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)V"))
        private void aci$noPersistingChargeIndicator(float size,float level,int time,Vec3 location,LivingEntity a,CompoundTag n,ManasSkillInstance i,int mode,
                Pair<Double,Double> quote,Operation<Void> stock){
            if(!ScopedExplosionField.cosmetic(a,n))stock.call(size,level,time,location,a,n,i,mode,quote);
        }
        @WrapOperation(method="onHeld",require=3,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(Ljava/lang/String;FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FFLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
        private MagicCircle aci$onlyScopedPrivateChargeVisualization(String kind,float size,int time,MagicCircleVariant v,boolean follows,LivingEntity a,
                CompoundTag n,float y,float extra,Vec3 pos,ManasSkillInstance i,int mode,Pair<Double,Double> q,Operation<MagicCircle> stock){
            return ScopedExplosionField.cosmetic(a,n)?null:stock.call(kind,size,time,v,follows,a,n,y,extra,pos,i,mode,q);
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
        private boolean aci$measuredTier4NativeDebit(LivingEntity a,ManasSkillInstance i,int mode,float f,Operation<Boolean> stock){
            return ScopedExplosionField.debit(a,i,mode,f,()->stock.call(a,i,mode,f));
        }
        @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$exactNativeField(Level w,Entity e,Operation<Boolean> stock){
            return ScopedExplosionField.spawn(w,e,()->stock.call(w,e));
        }
    }
    @Pseudo @Mixin(value=MagicExplosion.class,remap=false)
    abstract class Body implements ScopedExplosionField.BodyHook{
        @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$nativeFieldAuthority(CallbackInfo cb){
            var e=(MagicExplosion)(Object)this;if(!ScopedExplosionField.valid(e)||!ScopedChainExplosion.validField(e)){e.discard();cb.cancel();}
        }
        @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$originalNativeFieldContact(Entity t,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedExplosionField.allowed((MagicExplosion)(Object)this,t)||!ScopedChainExplosion.allowField((MagicExplosion)(Object)this,t))cb.setReturnValue(false);
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/magic/field/MagicExplosion;shouldGrief()Z"))
        private boolean aci$ownedNeverWritesBlocks(MagicExplosion e,Operation<Boolean> stock){
            return !ScopedExplosionField.marked(e)&&!ScopedChainExplosion.marked(e)&&stock.call(e);
        }
        @WrapOperation(method="hitTarget",require=2,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/effect/EffectStorage;setCameraShake(Lnet/minecraft/world/entity/Entity;DFI)V"))
        private void aci$noOwnedPlayerCamera(Entity e,double range,float a,int t,Operation<Void> stock){
            if(!ScopedExplosionField.marked(e)&&!ScopedChainExplosion.marked(e))stock.call(e,range,a,t);
        }
        @WrapOperation(method="hitTarget",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;players()Ljava/util/List;"))
        private List<ServerPlayer> aci$noOwnedPlayerFlash(ServerLevel w,Operation<List<ServerPlayer>> stock){
            var e=(MagicExplosion)(Object)this;
            return ScopedExplosionField.marked(e)||ScopedChainExplosion.marked(e)?List.of():stock.call(w);
        }
        @WrapOperation(method="hitTarget",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
        private <E extends Entity> List<E> aci$ownerBoundActualRoster(Level w,Class<E> c,AABB box,Operation<List<E>> stock){
            var e=(MagicExplosion)(Object)this;
            return ScopedChainExplosion.roster(e,ScopedExplosionField.roster(e,stock.call(w,c,box)));
        }
        @WrapOperation(method="hitTarget",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/magic/field/MagicExplosion;applyEffect(Lnet/minecraft/world/entity/LivingEntity;Z)V"))
        private void aci$lateActualNativeHit(MagicExplosion e,LivingEntity t,boolean first,Operation<Void> stock){
            if(ScopedExplosionField.allowed(e,t)&&ScopedChainExplosion.allowField(e,t))stock.call(e,t,first);
        }
    }
}
