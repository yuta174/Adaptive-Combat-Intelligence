package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedWoeHeavyHeart;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedWoeHeavyHeartMixins {
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.woe.AbstractWoeSkill",remap=false)
    abstract class Entry implements ScopedWoeHeavyHeart.EntryHook {}
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.woe.WoePowers$Curse",remap=false)
    abstract class Record implements ScopedWoeHeavyHeart.RecordHook {
        @Override @Accessor("owner") public abstract UUID aci$owner();
        @Override @Accessor("target") public abstract WeakReference<LivingEntity> aci$target();
        @Override @Accessor("until") public abstract long aci$until();
        @Override @Accessor("lockUntil") public abstract long aci$lockUntil();
        @Override @Accessor("nextToggle") public abstract long aci$nextToggle();
        @Override @Accessor("switchUltimates") public abstract boolean aci$switchUltimates();
        @Override @Accessor("mpCap") public abstract double aci$mpCap();
    }
    @Pseudo @Mixin(targets=ScopedWoeHeavyHeart.POWERS,remap=false)
    abstract class Native {
        @Shadow @Final private static Map<UUID,?> CURSES;
        @WrapOperation(method="heavyHeart",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/util/TRNHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private static LivingEntity aci$actualRay(LivingEntity a,double range,boolean ignoreAllies,Operation<LivingEntity> stock){
            return ScopedWoeHeavyHeart.select(CURSES,a,range,ignoreAllies,()->stock.call(a,range,ignoreAllies));
        }
        @WrapOperation(method="heavyHeart",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
        private static void aci$trueCost(IExistence ex,double amount,Operation<Void> stock,
                @Local(argsOnly=true) LivingEntity a,@Local(argsOnly=true) ManasSkillInstance i,@Local(argsOnly=true) int mode){
            ScopedWoeHeavyHeart.pay(ex,amount,a,i,mode,()->stock.call(ex,amount),CURSES);
        }
        @WrapOperation(method="heavyHeart",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$record(Map<Object,Object> m,Object key,Object value,Operation<Object> stock,
                @Local(argsOnly=true) LivingEntity a,@Local(argsOnly=true) ManasSkillInstance i,@Local(argsOnly=true) int mode){
            return ScopedWoeHeavyHeart.bind(m,key,value,a,i,mode,()->stock.call(m,key,value));
        }
        @WrapOperation(method={"uniqueLocked","noteBitterKill"},require=2,at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$onlyLiveLock(Map<?,?> m,Object key,Operation<Object> stock,@Local(argsOnly=true) LivingEntity t){
            return ScopedWoeHeavyHeart.nativeRead(stock.call(m,key),t);
        }
        @WrapMethod(method="tickCurses")
        private static void aci$nativeTickScope(LivingEntity a,long now,Operation<Void> stock){
            ScopedWoeHeavyHeart.tickCurses(a,()->stock.call(a,now));
        }
        @WrapOperation(method="tickCurses",require=1,at=@At(value="INVOKE",target="Ljava/util/Map$Entry;getValue()Ljava/lang/Object;"))
        private static Object aci$nativeIteratorIdentity(Map.Entry<?,?> entry,Operation<Object> stock){
            return ScopedWoeHeavyHeart.inTick(stock.call(entry));
        }
        @WrapOperation(method="tickCurses",require=1,at=@At(value="INVOKE",target="Ljava/lang/ref/WeakReference;get()Ljava/lang/Object;"))
        private static Object aci$nativeOriginal(WeakReference<?> ref,Operation<Object> stock){
            return ScopedWoeHeavyHeart.target(stock.call(ref));
        }
        @WrapOperation(method="tickCurses",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
        private static void aci$guardCap(IExistence ex,double cap,Operation<Void> stock){
            if(ScopedWoeHeavyHeart.mayClamp(ex,cap))stock.call(ex,cap);
        }
        @WrapOperation(method="tickCurses",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/skill/unique/woe/WoePowers;switchOff(Lnet/minecraft/world/entity/LivingEntity;Z)Z"))
        private static boolean aci$guardToggleSweep(LivingEntity t,boolean allowUlt,Operation<Boolean> stock){
            return ScopedWoeHeavyHeart.maySwitch(t)&&stock.call(t,allowUlt);
        }
    }
}
