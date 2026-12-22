package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSwallowReturn;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import java.util.function.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedSwallowReturnMixins {
    @Pseudo @Mixin(targets=ScopedSwallowReturn.TYPE,remap=false)
    abstract static class Skill implements ScopedSwallowReturn.Woven {
        @WrapMethod(method="onPressed")
        private void aci$realInput(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            if(ScopedSwallowReturn.enter(a,i,key,mode))stock.call(i,a,key,mode);
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"),require=1)
        private boolean aci$one6000Aura(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
            return ScopedSwallowReturn.debit(a,aura,mp,()->stock.call(a,aura,mp));
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"),require=1)
        private void aci$nativeMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedSwallowReturn.mastery(a,i))stock.call(i,a);
        }
        @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"),require=1)
        private void aci$nativeCooldown(ManasSkillInstance i,int cd,int mode,Operation<Void> stock,
            ManasSkillInstance source,LivingEntity actor,int key,int inputMode){
            ScopedSwallowReturn.cooldown(i,actor,cd,mode,()->stock.call(i,cd,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedSwallowReturn.BLADE,remap=false)
    interface Row extends ScopedSwallowReturn.NativeBlade {
        @Override @Accessor("caster") LivingEntity aci$swallowCaster();
        @Override @Accessor("level") ServerLevel aci$swallowLevel();
        @Override @Accessor("origin") Vec3 aci$swallowOrigin();
        @Override @Accessor("forward") Vec3 aci$swallowForward();
        @Override @Accessor("side") Vec3 aci$swallowSide();
        @Override @Accessor("last") Vec3 aci$swallowLast();
        @Override @Accessor("range") double aci$swallowRange();
        @Override @Accessor("width") double aci$swallowWidth();
        @Override @Accessor("radius") double aci$swallowRadius();
        @Override @Accessor("flight") int aci$swallowFlight();
        @Override @Accessor("start") long aci$swallowStart();
        @Override @Accessor("damage") float aci$swallowDamage();
        @Override @Accessor("source") Supplier<?> aci$swallowSource();
        @Override @Accessor("outHits") Set<?> aci$swallowOut();
        @Override @Accessor("backHits") Set<?> aci$swallowBack();
    }
    @Pseudo @Mixin(targets=ScopedSwallowReturn.TICKER,remap=false)
    abstract static class Ticker {
        @WrapOperation(method="throwBlade",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$actualBlade(List<?> list,Object row,Operation<Boolean> stock){
            return ScopedSwallowReturn.admit(list,row,()->stock.call(list,row));
        }
        @WrapMethod(method="tickBlades")
        private static void aci$nativeFlight(Operation<Void> stock){ScopedSwallowReturn.tick(()->stock.call());}
        @WrapOperation(method="tickBlades",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0),require=1)
        private static Object aci$outerBlade(Iterator<?> it,Operation<Object> stock){return ScopedSwallowReturn.next(stock.call(it));}
        @WrapOperation(method="tickBlades",at=@At(value="INVOKE",target=
            "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
        private static <E extends Entity> List<E> aci$exactSweep(ServerLevel w,Class<E> k,AABB b,Predicate<? super E> p,Operation<List<E>> stock){
            return ScopedSwallowReturn.query(w,k,b,p,()->stock.call(w,k,b,p));
        }
        @WrapOperation(method="tickBlades",at=@At(value="INVOKE",target="Ljava/util/Set;add(Ljava/lang/Object;)Z"),require=1)
        private static boolean aci$onePerTurn(Set<?> set,Object id,Operation<Boolean> stock){
            return ScopedSwallowReturn.set(set,id,()->stock.call(set,id));
        }
        @WrapOperation(method="tickBlades",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
            target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=1)
        private static void aci$exactIFrame(LivingEntity t,int n,Operation<Void> stock){
            if(ScopedSwallowReturn.reset(t,n))stock.call(t,n);
        }
        @WrapOperation(method="tickBlades",at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
        private static boolean aci$exactAuraHit(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedSwallowReturn.hit(t,d,n,()->stock.call(t,d,n));
        }
    }
}
