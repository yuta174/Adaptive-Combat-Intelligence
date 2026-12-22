package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedArkTwin;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Exact pinned Holy Chest and Saint's Coat effect-admission and lifetime seams. */
public final class ScopedArkProtectionMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String M="Lio/github/manasmods/tensura/ability/magic/Magic;";
    private static final String V="Lnet/minecraft/world/phys/Vec3;";
    private static final String A="Lcom/github/hvnbael/trnightmare/ability/magic/ark/ArkHelper;";
    private static final String G="Lcom/github/hvnbael/trnightmare/ability/skill/unique/triskelion/TriskelionGrace;";
    private static final String E="Lnet/minecraft/world/effect/MobEffectInstance;";
    private static final String H="Lnet/minecraft/core/Holder;";
    private static final String S="Lnet/minecraft/server/MinecraftServer;";
    private static final String U="Ljava/util/UUID;";
    private static final String PAY=A+"pay("+L+"DI)Z";
    private static final String ADD=L+"addEffect("+E+")Z";
    private static final String REMOVE=L+"removeEffect("+H+")Z";
    private static final String FIND=A+"find("+S+U+")"+L;
    private static final String SEARCH="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";

    @Pseudo @Mixin(targets=ScopedArkTwin.CHEST_TYPE,remap=false)
    abstract static class Chest implements ScopedArkTwin.Woven {
        @WrapMethod(method="onRelease")
        private void aci$chest(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedArkTwin.releaseBody(ScopedArkTwin.CHEST,a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=PAY))
        private boolean aci$fee(LivingEntity a,double mp,int sp,Operation<Boolean> stock){
            return ScopedArkTwin.pay(a,mp,sp,()->stock.call(a,mp,sp));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
        private LivingEntity aci$target(LivingEntity a,double r,boolean allied,Operation<LivingEntity> stock){
            return ScopedArkTwin.original(a,r,allied,()->stock.call(a,r,allied));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$cool(ManasSkillInstance i,int secs,int m,Operation<Void> stock){
            ScopedArkTwin.cooldown(i,secs,m,()->stock.call(i,secs,m));
        }
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.COAT_TYPE,remap=false)
    abstract static class Coat implements ScopedArkTwin.Woven {
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedArkTwin.holdBody(ScopedArkTwin.COAT,a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedArkTwin.releaseBody(ScopedArkTwin.COAT,a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=PAY))
        private boolean aci$fee(LivingEntity a,double mp,int sp,Operation<Boolean> stock){
            return ScopedArkTwin.pay(a,mp,sp,()->stock.call(a,mp,sp));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$effect(LivingEntity a,MobEffectInstance effect,Operation<Boolean> stock){
            return ScopedArkTwin.coatStatus(a,effect,()->stock.call(a,effect));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=G+"shareCoat("+L+"I)V"))
        private void aci$share(LivingEntity a,int ticks,Operation<Void> stock){
            ScopedArkTwin.coatShare(a,ticks,()->stock.call(a,ticks));
        }
        @WrapOperation(method="end",require=1,at=@At(value="INVOKE",target=REMOVE))
        private static boolean aci$remove(LivingEntity a,Holder<MobEffect> kind,Operation<Boolean> stock){
            return ScopedArkTwin.coatRemove(a,kind,()->stock.call(a,kind));
        }
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.HELPER+"$Seal",remap=false)
    abstract static class Seal implements ScopedArkTwin.NativeSeal {
        @Accessor("caster") public abstract UUID aci$sealCaster();
        @Accessor("anchor") public abstract Vec3 aci$sealAnchor();
        @Accessor("start") public abstract long aci$sealStart();
        @Accessor("until") public abstract long aci$sealUntil();
        @Accessor("instance") public abstract ManasSkillInstance aci$sealInstance();
        @Accessor("mode") public abstract int aci$sealMode();
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.HELPER,remap=false)
    abstract static class Native {
        @WrapMethod(method="seal")
        private static void aci$seal(Magic spell,ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode,Operation<Void> stock){
            ScopedArkTwin.chestSeal(spell,i,a,t,mode,()->stock.call(spell,i,a,t,mode));
        }
        @WrapOperation(method="seal",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$row(Map<?,?> map,Object key,Object value,Operation<Object> stock){
            return ScopedArkTwin.chestRow(map,key,value,()->stock.call(map,key,value));
        }
        @WrapOperation(method="seal",require=2,at=@At(value="INVOKE",target=ADD))
        private static boolean aci$status(LivingEntity t,MobEffectInstance effect,Operation<Boolean> stock){
            return ScopedArkTwin.chestStatus(t,effect,()->stock.call(t,effect));
        }
        @WrapMethod(method="tickSeals")
        private static void aci$tick(MinecraftServer s,Operation<Void> stock){
            ScopedArkTwin.tickSeals(s,()->stock.call(s));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target="Ljava/util/Map$Entry;getValue()Ljava/lang/Object;"))
        private static Object aci$record(Map.Entry<?,?> e,Operation<Object> stock){
            return ScopedArkTwin.selectSeal(e,()->stock.call(e));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target=FIND,ordinal=0))
        private static LivingEntity aci$victim(MinecraftServer s,UUID id,Operation<LivingEntity> stock){
            return ScopedArkTwin.sealFind(id,false,()->stock.call(s,id));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target=FIND,ordinal=1))
        private static LivingEntity aci$caster(MinecraftServer s,UUID id,Operation<LivingEntity> stock){
            return ScopedArkTwin.sealFind(id,true,()->stock.call(s,id));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target=A+"hold("+L+V+")V"))
        private static void aci$pin(LivingEntity t,Vec3 anchor,Operation<Void> stock){
            ScopedArkTwin.sealMotion(t,anchor,()->stock.call(t,anchor));
        }
        @WrapOperation(method="hold",require=1,at=@At(value="INVOKE",target=L+"setDeltaMovement("+V+")V"))
        private static void aci$velocity(LivingEntity t,Vec3 motion,Operation<Void> stock){
            ScopedArkTwin.sealKinetics(t,motion.equals(Vec3.ZERO),()->stock.call(t,motion));
        }
        @WrapOperation(method="hold",require=1,at=@At(value="FIELD",target=L+"fallDistance:F",opcode=Opcodes.PUTFIELD))
        private static void aci$fall(LivingEntity t,float fall,Operation<Void> stock){
            ScopedArkTwin.sealKinetics(t,fall==0F,()->stock.call(t,fall));
        }
        @WrapOperation(method="hold",require=1,at=@At(value="FIELD",target=L+"hurtMarked:Z",opcode=Opcodes.PUTFIELD))
        private static void aci$marked(LivingEntity t,boolean yes,Operation<Void> stock){
            ScopedArkTwin.sealKinetics(t,yes,()->stock.call(t,yes));
        }
        @WrapOperation(method="hold",require=1,at=@At(value="INVOKE",target=L+"teleportTo(DDD)V"))
        private static void aci$anchor(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedArkTwin.sealTeleport(t,x,y,z,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target=A+"drain("+L+"D)V"))
        private static void aci$drain(LivingEntity t,double ratio,Operation<Void> stock){
            ScopedArkTwin.sealDrain(t,ratio,()->stock.call(t,ratio));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target=G+"chestRestore("+L+")V"))
        private static void aci$restore(LivingEntity a,Operation<Void> stock){
            ScopedArkTwin.sealRestore(a,()->stock.call(a));
        }
        @WrapOperation(method="tickSeals",require=2,at=@At(value="INVOKE",target="Ljava/util/Iterator;remove()V"))
        private static void aci$detach(Iterator<?> row,Operation<Void> stock){
            ScopedArkTwin.sealDetach(()->stock.call(row));
        }
        @WrapOperation(method="tickSeals",require=2,at=@At(value="INVOKE",target=REMOVE))
        private static boolean aci$clear(LivingEntity t,Holder<MobEffect> effect,Operation<Boolean> stock){
            return ScopedArkTwin.unseal(t,effect,()->stock.call(t,effect));
        }
        @WrapOperation(method="tickSeals",require=1,at=@At(value="INVOKE",target=A+"smite("+M+I+L+L+"FI)Z"))
        private static boolean aci$smite(Magic m,ManasSkillInstance i,LivingEntity a,LivingEntity t,float raw,int mode,Operation<Boolean> stock){
            return ScopedArkTwin.sealHit(m,i,a,t,raw,mode,()->stock.call(m,i,a,t,raw,mode));
        }
        @WrapOperation(method="smite",require=1,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD))
        private static void aci$sealFrames(LivingEntity t,int ticks,Operation<Void> stock){
            ScopedArkTwin.sealIFrames(t,ticks,()->stock.call(t,ticks));
        }
        @WrapOperation(method="smite",require=1,at=@At(value="INVOKE",target=L+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$sealHit(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedArkTwin.sealHurt(t,d,raw,()->stock.call(t,d,raw));
        }
        @WrapOperation(method="onIncomingDamage",require=1,at=@At(value="INVOKE",target=L+"hasEffect("+H+")Z"))
        private static boolean aci$coatHit(LivingEntity a,Holder<MobEffect> kind,Operation<Boolean> stock,
            @Local(argsOnly=true) LivingIncomingDamageEvent event){
            return ScopedArkTwin.coatHit(a,kind,event,()->stock.call(a,kind));
        }
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.GRACE,remap=false)
    abstract static class Grace {
        @WrapOperation(method="chestRestore",require=1,at=@At(value="INVOKE",target=SEARCH))
        private static <T extends LivingEntity> List<T> aci$restoreTo(ServerLevel w,Class<T> c,AABB box,
                Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedArkTwin.sealAllies(w,c,box,p,q->stock.call(w,c,box,q));
        }
        @WrapOperation(method="chestRestore",require=1,at=@At(value="INVOKE",target=G+"restoreSpirit("+L+"D)V"))
        private static void aci$restoreSpirit(LivingEntity t,double amount,Operation<Void> stock){
            ScopedArkTwin.sealSpirit(t,amount,()->stock.call(t,amount));
        }
    }
    private ScopedArkProtectionMixins(){}
}
