package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMoonNightBlade;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedMoonNightBladeMixins {
    static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    static final String ENERGY="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(";
    static final String FLAT=ENERGY+L+"DD)Z", LEARNED=ENERGY+L+I+"I)Z";
    static final String FRAMES=L+"invulnerableTime:I", HIT=L+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z";
    static final String MOVE=L+"teleportTo(DDD)V", COOL=I+"setCoolDown(II)V";
    static final String SUPPORT="Lcom/github/hvnbael/trnightmare/ability/battlewill/ArtSupport;";
    static final String TAG=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;";

    @Pseudo @Mixin(targets=ScopedMoonNightBlade.MOON_CLASS,remap=false)
    abstract static class Moon implements ScopedMoonNightBlade.Hook {
        @WrapMethod(method="onPressed")
        private void aci$start(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedMoonNightBlade.pressBody(ScopedMoonNightBlade.MOON,a,i,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedMoonNightBlade.held(a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$finish(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedMoonNightBlade.releaseBody(a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapMethod(method="tickEveryTick")
        private void aci$watch(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedMoonNightBlade.watch(a,i,()->stock.call(i,a));
        }
        @WrapOperation(method={"onPressed","onHeld","onRelease","tickEveryTick"},require=4,at=@At(value="INVOKE",target=TAG))
        private CompoundTag aci$chargeTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedMoonNightBlade.state(i,()->stock.call(i));
        }
        @WrapOperation(method="cleanup",require=1,at=@At(value="INVOKE",target=TAG))
        private static CompoundTag aci$cleanupTag(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedMoonNightBlade.state(i,()->stock.call(i));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=SUPPORT+
            "transientModifier("+L+"Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)V"))
        private void aci$slow(LivingEntity a,Holder<Attribute> field,ResourceLocation id,double amount,AttributeModifier.Operation op,Operation<Void> stock){
            ScopedMoonNightBlade.slowApply(a,field,id,amount,op,()->stock.call(a,field,id,amount,op));
        }
        @WrapOperation(method="cleanup",require=1,at=@At(value="INVOKE",target=SUPPORT+
            "removeModifier("+L+"Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;)V"))
        private static void aci$unSlow(LivingEntity a,Holder<Attribute> field,ResourceLocation id,Operation<Void> stock){
            ScopedMoonNightBlade.slowCleanup(a,field,id,()->stock.call(a,field,id));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=FLAT))
        private boolean aci$paid(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
            return ScopedMoonNightBlade.flat(a,ap,mp,()->stock.call(a,ap,mp));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends LivingEntity> List<T> aci$onlyOriginal(Level w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedMoonNightBlade.sweep(w,type,box,p,q->stock.call(w,type,box,q));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=MOVE))
        private void aci$move(LivingEntity a,double x,double y,double z,Operation<Void> stock){
            ScopedMoonNightBlade.move(a,x,y,z,()->stock.call(a,x,y,z));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$velocity(LivingEntity a,Vec3 d,Operation<Void> stock){ScopedMoonNightBlade.velocity(a,d,()->stock.call(a,d));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="FIELD",target=L+"hurtMarked:Z",opcode=Opcodes.PUTFIELD))
        private void aci$impulse(LivingEntity a,boolean b,Operation<Void> stock){ScopedMoonNightBlade.motionMarker(a,b,()->stock.call(a,b));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=L+"resetFallDistance()V"))
        private void aci$fall(LivingEntity a,Operation<Void> stock){ScopedMoonNightBlade.fall(a,()->stock.call(a));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="FIELD",target=FRAMES,opcode=Opcodes.PUTFIELD))
        private void aci$reset(LivingEntity t,int n,Operation<Void> stock){ScopedMoonNightBlade.resetFrames(t,n,()->stock.call(t,n));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=HIT))
        private boolean aci$hit(LivingEntity t,DamageSource s,float n,Operation<Boolean> stock){
            return ScopedMoonNightBlade.hit(t,s,n,()->stock.call(t,s,n));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=COOL))
        private void aci$end(ManasSkillInstance i,int sec,int mode,Operation<Void> stock){ScopedMoonNightBlade.cooldown(i,sec,mode,()->stock.call(i,sec,mode));}
    }

    @Pseudo @Mixin(targets=ScopedMoonNightBlade.NIGHT_CLASS,remap=false)
    abstract static class Night implements ScopedMoonNightBlade.Hook {
        @WrapMethod(method="onPressed")
        private void aci$start(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedMoonNightBlade.pressBody(ScopedMoonNightBlade.NIGHT,a,i,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=TAG))
        private CompoundTag aci$targetTag(ManasSkillInstance i,Operation<CompoundTag> stock){return ScopedMoonNightBlade.state(i,()->stock.call(i));}
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=LEARNED))
        private boolean aci$learnedFee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedMoonNightBlade.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=FLAT))
        private boolean aci$bothBranchesFee(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
            return ScopedMoonNightBlade.flat(a,ap,mp,()->stock.call(a,ap,mp));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/battlewill/BattlewillHelper;getTarget("+L+"D)"+L))
        private LivingEntity aci$actualOriginal(LivingEntity a,double r,Operation<LivingEntity> stock){
            return ScopedMoonNightBlade.ray(a,r,()->stock.call(a,r));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;"))
        private Entity aci$selectedMark(ServerLevel w,UUID id,Operation<Entity> stock){
            return ScopedMoonNightBlade.cached(w,id,()->stock.call(w,id));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=MOVE))
        private void aci$teleport(LivingEntity a,double x,double y,double z,Operation<Void> stock){
            ScopedMoonNightBlade.move(a,x,y,z,()->stock.call(a,x,y,z));
        }
        @WrapOperation(method="onPressed",require=2,at=@At(value="FIELD",target=FRAMES,opcode=Opcodes.PUTFIELD))
        private void aci$reset(LivingEntity t,int n,Operation<Void> stock){ScopedMoonNightBlade.resetFrames(t,n,()->stock.call(t,n));}
        @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=HIT))
        private boolean aci$hit(LivingEntity t,DamageSource s,float n,Operation<Boolean> stock){
            return ScopedMoonNightBlade.hit(t,s,n,()->stock.call(t,s,n));
        }
        @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=L+"heal(F)V"))
        private void aci$heal(LivingEntity a,float n,Operation<Void> stock){ScopedMoonNightBlade.heal(a,n,()->stock.call(a,n));}
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putUUID(Ljava/lang/String;Ljava/util/UUID;)V"))
        private void aci$mark(CompoundTag tag,String key,UUID id,Operation<Void> stock){ScopedMoonNightBlade.mark(tag,key,id,()->stock.call(tag,key,id));}
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=COOL))
        private void aci$end(ManasSkillInstance i,int sec,int mode,Operation<Void> stock){ScopedMoonNightBlade.cooldown(i,sec,mode,()->stock.call(i,sec,mode));}
    }
    private ScopedMoonNightBladeMixins(){}
}
