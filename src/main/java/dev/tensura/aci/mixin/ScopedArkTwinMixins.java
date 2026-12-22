package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedArkTwin;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedArkTwinMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String M="Lio/github/manasmods/tensura/ability/magic/Magic;";
    private static final String V="Lnet/minecraft/world/phys/Vec3;";
    private static final String ARK="Lcom/github/hvnbael/trnightmare/ability/magic/ark/ArkHelper;";
    private static final String GRACE="Lcom/github/hvnbael/trnightmare/ability/skill/unique/triskelion/TriskelionGrace;";
    private static final String PAY=ARK+"pay("+L+"DI)Z";
    private static final String COOL=I+"setCoolDown(II)V";
    private static final String SEARCH="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";

    @Pseudo @Mixin(targets=ScopedArkTwin.HELPER+"$Mark",remap=false)
    abstract static class MarkRecord implements ScopedArkTwin.NativeMark {
        @Accessor("caster") public abstract UUID aci$caster();
        @Accessor("until") public abstract long aci$until();
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.MARK_TYPE,remap=false)
    abstract static class Ark implements ScopedArkTwin.Woven {
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedArkTwin.holdBody(ScopedArkTwin.MARK,a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedArkTwin.releaseBody(ScopedArkTwin.MARK,a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=PAY))
        private boolean aci$fee(LivingEntity a,double mp,int sp,Operation<Boolean> stock){return ScopedArkTwin.pay(a,mp,sp,()->stock.call(a,mp,sp));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
        private LivingEntity aci$target(LivingEntity a,double range,boolean allied,Operation<LivingEntity> stock){
            return ScopedArkTwin.original(a,range,allied,()->stock.call(a,range,allied));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=COOL))
        private void aci$cool(ManasSkillInstance i,int secs,int mode,Operation<Void> stock){
            ScopedArkTwin.cooldown(i,secs,mode,()->stock.call(i,secs,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.RADIANCE_TYPE,remap=false)
    abstract static class Radiance implements ScopedArkTwin.Woven {
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedArkTwin.holdBody(ScopedArkTwin.RADIANCE,a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            ScopedArkTwin.releaseBody(ScopedArkTwin.RADIANCE,a,i,tick,key,mode,()->stock.call(i,a,tick,key,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$charge(LivingEntity a,MobEffectInstance status,Operation<Boolean> stock){return ScopedArkTwin.charge(a,status,()->stock.call(a,status));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=L+"removeEffect(Lnet/minecraft/core/Holder;)Z"))
        private boolean aci$uncharge(LivingEntity a,Holder<MobEffect> status,Operation<Boolean> stock){
            return ScopedArkTwin.clearCharge(a,status,()->stock.call(a,status));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=PAY))
        private boolean aci$fee(LivingEntity a,double mp,int sp,Operation<Boolean> stock){return ScopedArkTwin.pay(a,mp,sp,()->stock.call(a,mp,sp));}
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=SEARCH))
        private <T extends LivingEntity> List<T> aci$beam(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedArkTwin.enemies(w,type,box,p,q->stock.call(w,type,box,q));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target=COOL))
        private void aci$cool(ManasSkillInstance i,int secs,int mode,Operation<Void> stock){
            ScopedArkTwin.cooldown(i,secs,mode,()->stock.call(i,secs,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.HELPER,remap=false)
    abstract static class Native {
        @WrapMethod(method="markedTarget")
        private static LivingEntity aci$scopeExisting(LivingEntity a,Operation<LivingEntity> stock){
            return ScopedArkTwin.marked(a,()->stock.call(a));
        }
        @WrapMethod(method="mark")
        private static void aci$install(LivingEntity a,LivingEntity t,Operation<Void> stock){
            ScopedArkTwin.install(a,t,()->stock.call(a,t));
        }
        @WrapOperation(method="mark",require=2,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$admit(Map<?,?> map,Object key,Object object,Operation<Object> stock){
            return ScopedArkTwin.put(map,key,object,()->stock.call(map,key,object));
        }
        @WrapMethod(method="detonate")
        private static boolean aci$burst(Magic s,ManasSkillInstance i,LivingEntity a,float raw,int mode,Operation<Boolean> stock){
            return ScopedArkTwin.detonate(s,i,a,raw,mode,()->stock.call(s,i,a,raw,mode));
        }
        @WrapOperation(method="detonate",require=2,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$consume(Map<?,?> map,Object key,Operation<Object> stock){
            return ScopedArkTwin.remove(map,key,()->stock.call(map,key));
        }
        @WrapOperation(method="detonate",require=1,at=@At(value="INVOKE",target=SEARCH))
        private static <T extends LivingEntity> List<T> aci$blast(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedArkTwin.enemies(w,type,box,p,q->stock.call(w,type,box,q));
        }
        @WrapOperation(method="detonate",require=1,at=@At(value="INVOKE",target=L+"push(DDD)V"))
        private static void aci$push(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedArkTwin.push(t,x,y,z,()->stock.call(t,x,y,z));
        }
        @WrapOperation(method="detonate",require=1,at=@At(value="FIELD",target=L+"hurtMarked:Z",opcode=Opcodes.PUTFIELD))
        private static void aci$impulse(LivingEntity t,boolean b,Operation<Void> stock){ScopedArkTwin.impulse(t,b,()->stock.call(t,b));}
        @WrapMethod(method="smite")
        private static boolean aci$smite(Magic s,ManasSkillInstance i,LivingEntity a,LivingEntity t,float n,int mode,Operation<Boolean> stock){
            return ScopedArkTwin.smite(s,i,a,t,n,mode,()->stock.call(s,i,a,t,n,mode));
        }
        @WrapOperation(method="smite",require=1,at=@At(value="FIELD",target=L+"invulnerableTime:I",opcode=Opcodes.PUTFIELD))
        private static void aci$iframes(LivingEntity t,int ticks,Operation<Void> stock){ScopedArkTwin.iframes(t,ticks,()->stock.call(t,ticks));}
        @WrapOperation(method="smite",require=1,at=@At(value="INVOKE",target=L+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$hurt(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedArkTwin.hurt(t,d,raw,()->stock.call(t,d,raw));
        }
    }
    @Pseudo @Mixin(targets=ScopedArkTwin.GRACE,remap=false)
    abstract static class Grace {
        @WrapMethod(method="arkBlessing")
        private static void aci$bless(LivingEntity a,Vec3 p,double radius,Operation<Void> stock){
            ScopedArkTwin.bless(a,p,radius,()->stock.call(a,p,radius));
        }
        @WrapMethod(method="radianceCleanse")
        private static void aci$cleanse(LivingEntity a,Vec3 from,Vec3 end,double radius,Operation<Void> stock){
            ScopedArkTwin.cleanse(a,from,end,radius,()->stock.call(a,from,end,radius));
        }
        @WrapOperation(method={"arkBlessing","radianceCleanse"},require=2,at=@At(value="INVOKE",target=SEARCH))
        private static <T extends LivingEntity> List<T> aci$friends(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedArkTwin.friends(w,type,box,p,q->stock.call(w,type,box,q));
        }
        @WrapOperation(method="arkBlessing",require=1,at=@At(value="INVOKE",target=GRACE+"heal("+L+"D)V"))
        private static void aci$selfHealing(LivingEntity a,double n,Operation<Void> stock){ScopedArkTwin.heal(a,n,()->stock.call(a,n));}
    }
    private ScopedArkTwinMixins(){}
}
