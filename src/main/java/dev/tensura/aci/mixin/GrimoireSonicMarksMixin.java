package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire",remap=false)
abstract class GrimoireSonicMarksMixin {
    @WrapOperation(method="markResonant",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$ownResonance(Map<?,?> map,Object key,Object val,Operation<Object> original,
            ServerLevel w,LivingEntity target,LivingEntity caster,DamageSource d,int ticks){
        return GrimoireBursts.markResonance(map,key,val,w,target,caster,d,ticks,()->original.call(map,key,val));
    }
    @WrapOperation(method="onDamaged",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$exactConfirmedHit(Map<?,?> map,Object key,Operation<Object> original,LivingDamageEvent.Post hit){
        return GrimoireBursts.resonanceTally(original.call(map,key),hit);
    }
    @WrapOperation(method="tickResonant",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/Grimoire$Resonant;until:J"))
    private static long aci$expireOwnedIfInvalid(@Coerce Object record,Operation<Long> original){
        return GrimoireBursts.resonanceUntil(record,original.call(record));
    }
    @WrapMethod(method="burst")
    private static void aci$oneNativeBurst(@Coerce Object record,Operation<Void> original){
        GrimoireBursts.resonanceBurst(record,()->original.call(record));
    }
    @WrapOperation(method="burst",require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$oneSoundVictim(LivingEntity t,DamageSource d,float damage,Operation<Void> original){
        if(GrimoireBursts.resonanceHit(t,d,damage))original.call(t,d,damage);
    }
    @WrapOperation(method="burst",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private static List<LivingEntity> aci$noShrapnel(ServerLevel w,LivingEntity a,Vec3 p,double radius,boolean line,Operation<List<LivingEntity>> original){
        return GrimoireBursts.resonanceScoped()?List.of():original.call(w,a,p,radius,line);
    }
    @WrapMethod(method="noteHit")
    private static boolean aci$nativeNoteOwnership(UUID target,int needed,int duration,Operation<Boolean> original){
        return GrimoireBursts.shatterNote(target,needed,duration,()->original.call(target,needed,duration));
    }
}
