package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedWoeRest;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedWoeRest.POWERS,remap=false)
abstract class ScopedWoeRestBodyMixin {
    @WrapOperation(method="restHeld",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$ownExactRest(Map<?,?> map,Object key,Object value,Operation<Object> stock){
        return ScopedWoeRest.publish(map,key,value,()->stock.call(map,key,value));
    }
    @WrapOperation(method="restReleased",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$releaseExactRest(Map<?,?> map,Object key,Operation<Object> stock){
        return ScopedWoeRest.retire(map,key,()->stock.call(map,key));
    }
    @WrapOperation(method="restHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putDouble(Ljava/lang/String;D)V"))
    private static void aci$recordNativeBank(CompoundTag tag,String key,double declared,Operation<Void> stock){
        ScopedWoeRest.deposit(tag,key,declared,()->stock.call(tag,key,declared));
    }
    @WrapOperation(method="blockade",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$onlyActualOriginal(Level level,Class<LivingEntity> type,AABB box,Predicate<LivingEntity> select,
            Operation<List<LivingEntity>> stock,@Local(argsOnly=true) LivingEntity caster){
        return ScopedWoeRest.roster(caster,stock.call(level,type,box,select));
    }
    @WrapOperation(method="blockade",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$exactOriginalBlockade(LivingEntity target,MobEffectInstance status,Entity caster,Operation<Boolean> stock){
        return ScopedWoeRest.nativeBlockade(target,status,caster,()->stock.call(target,status,caster));
    }
    @WrapOperation(method="blocksTransmission",require=1,at=@At(value="INVOKE",target="Ljava/util/Map$Entry;getValue()Ljava/lang/Object;"))
    private static Object aci$readActualRest(Map.Entry<?,?> entry,Operation<Object> stock,
            @Share("nativeRest") LocalRef<Object> current){
        var exact=stock.call(entry);current.set(exact);return exact;
    }
    @WrapOperation(method="blocksTransmission",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/woe/WoePowers;exemptFromLock(Lnet/minecraft/world/entity/LivingEntity;Z)Z",remap=false))
    private static boolean aci$noUnrelatedWarpBlock(LivingEntity checked,boolean ult,Operation<Boolean> stock,
            @Share("nativeRest") LocalRef<Object> current){
        return !ScopedWoeRest.allowsNativeBlockade(current.get(),checked)||stock.call(checked,ult);
    }
}
