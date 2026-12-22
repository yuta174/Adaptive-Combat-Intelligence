package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNightmareStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedNightmareStances.BATTLE,remap=false)
abstract class ScopedNightmareStancesRayMixin implements ScopedNightmareStances.LockRay {
    @WrapMethod(method="lockedTarget")
    private static LivingEntity aci$ownedLockedTarget(LivingEntity a,double range,boolean allies,Operation<LivingEntity> original){
        if(!ScopedNightmareStances.beforeOwnedBattleRead(a,null))return null;
        return ScopedNightmareStances.afterOwnedBattleRead(a,original.call(a,range,allies));
    }
    @WrapMethod(method="validate")
    private static boolean aci$ownedLockUpkeep(ManasSkillInstance i,LivingEntity a,Operation<Boolean> original){
        return ScopedNightmareStances.beforeOwnedBattleRead(a,i)&&original.call(i,a);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",remap=false,
         target="Lcom/github/hvnbael/trnightmare/ability/battlewill/BattlewillHelper;getTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$exactBattleRay(LivingEntity a,double range,Operation<LivingEntity> original){
        return ScopedNightmareStances.nativeRay(a,original.call(a,range),range);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
         target="Lnet/minecraft/nbt/CompoundTag;putUUID(Ljava/lang/String;Ljava/util/UUID;)V"))
    private void aci$observeWrite(CompoundTag tag,String key,UUID uuid,Operation<Void> original){
        var before=tag.get(key);
        original.call(tag,key,uuid);
        ScopedNightmareStances.committedNativeLock(tag,key,uuid,before);
    }
}
