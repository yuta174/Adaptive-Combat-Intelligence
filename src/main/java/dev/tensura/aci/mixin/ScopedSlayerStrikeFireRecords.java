package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSlayerFireBrand;
import dev.tensura.aci.ScopedSlayerHazards;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedSlayerStrikeFireRecords {
    String PKG=ScopedSlayerFireBrand.PREFIX;
    String MAP_GET="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;";
    String MAP_PUT="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
    String PULSE="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z";

    @Pseudo @Mixin(targets=PKG+"SlayerWards$Brand",remap=false)
    abstract class Brand implements ScopedSlayerFireBrand.Brand {
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("caster") public abstract LivingEntity aci$caster();
        @Accessor("until") public abstract long aci$until();
    }
    @Pseudo @Mixin(targets=PKG+"SlayerArts$Burn",remap=false)
    abstract class Burn implements ScopedSlayerFireBrand.Burn {
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("striker") public abstract SlayerArts.Striker aci$striker();
        @Accessor("until") public abstract long aci$until();
        @Accessor("next") public abstract long aci$next();
    }
    @Pseudo @Mixin(targets=PKG+"SlayerWards",remap=false)
    abstract class Wards {
        @WrapOperation(method="brand",require=1,at=@At(value="INVOKE",target=MAP_PUT))
        private static Object aci$privateBrand(Map<?,?> map,Object key,Object value,Operation<Object> stock){
            return ScopedSlayerFireBrand.brandWrite(key,value,(side,row)->stock.call(side,key,row),map);
        }
        @WrapMethod(method="detonate")
        private static void aci$authenticSecondFireHit(ServerLevel w,SlayerArts.Striker k,LivingEntity t,Operation<Void> stock){
            ScopedSlayerFireBrand.detonate(w,k,t,()->stock.call(w,k,t));
        }
        @WrapOperation(method="detonate",require=1,at=@At(value="INVOKE",target=MAP_GET))
        private static Object aci$readOwnOriginalBrand(Map<?,?> map,Object key,Operation<Object> stock){
            return stock.call(ScopedSlayerFireBrand.detonateMap(map,key),key);
        }
        @WrapOperation(method="detonate",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$consumeOwnOriginalBrand(Map<?,?> map,Object key,Operation<Object> stock){
            return ScopedSlayerFireBrand.removeBrand(map,key,side->stock.call(side,key));
        }
        @WrapOperation(method="detonate",require=2,at=@At(value="INVOKE",target=PULSE))
        private static boolean aci$originalPulse(SlayerArts.Striker k,LivingEntity t,float raw,Operation<Boolean> stock){
            return ScopedSlayerFireBrand.detonationHit(k,t,raw)&&stock.call(k,t,raw);
        }
        @WrapOperation(method="detonate",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private static <T extends LivingEntity> List<T> aci$neverUseReentrantForeignSplash(ServerLevel w,Class<T> c,AABB b,Predicate<? super T> allowed,Operation<List<T>> stock){
            return ScopedSlayerFireBrand.nativeSplash()?stock.call(w,c,b,allowed):List.of();
        }
    }
    @Pseudo @Mixin(targets=PKG+"SlayerArts",remap=false)
    abstract class Burns {
        @WrapMethod(method="blackBurn")
        private static void aci$exactBrandResidue(SlayerArts.Striker k,LivingEntity t,float seconds,Operation<Void> stock){
            ScopedSlayerFireBrand.burn(k,t,seconds,()->stock.call(k,t,seconds));
        }
        @WrapOperation(method="blackBurn",require=1,at=@At(value="INVOKE",target=MAP_GET))
        private static Object aci$readOwnedResidue(Map<?,?> map,Object id,Operation<Object> stock){
            return stock.call(ScopedSlayerFireBrand.burnMap(map,id),id);
        }
        @WrapOperation(method="blackBurn",require=1,at=@At(value="INVOKE",target=MAP_PUT))
        private static Object aci$writeOwnedResidue(Map<?,?> map,Object id,Object value,Operation<Object> stock){
            return ScopedSlayerFireBrand.burnWrite(map,id,value,(side,row)->stock.call(side,id,row));
        }
        @WrapMethod(method="tickBurns")
        private static void aci$nativeDisjointBurnControllers(MinecraftServer s,Operation<Void> stock){
            ScopedSlayerFireBrand.tickBurns(s,()->stock.call(s));
        }
        @WrapOperation(method="tickBurns",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;isEmpty()Z"))
        private static boolean aci$ownEmpty(Map<?,?> map,Operation<Boolean> stock){
            return stock.call(ScopedSlayerFireBrand.burnTickMap(map));
        }
        @WrapOperation(method="tickBurns",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;values()Ljava/util/Collection;"))
        private static Collection<?> aci$ownValues(Map<?,?> map,Operation<Collection<?>> stock){
            return stock.call(ScopedSlayerFireBrand.burnTickMap(map));
        }
        @WrapOperation(method="tickBurns",require=1,at=@At(value="INVOKE",target=PULSE))
        private static boolean aci$oneNativeResidue(SlayerArts.Striker k,LivingEntity t,float dmg,Operation<Boolean> stock){
            if(!ScopedSlayerFireBrand.burnHit(k,t,dmg))return false;
            boolean[] nativeResult={false};ScopedSlayerHazards.hit(k,t,()->nativeResult[0]=stock.call(k,t,dmg));return nativeResult[0];
        }
    }
}
