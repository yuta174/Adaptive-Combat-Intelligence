package dev.tensura.aci.mixin;

import java.util.List;
import java.util.Map;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresGeysers;
import dev.tensura.aci.NightmaresLances;
import dev.tensura.aci.NightmaresUnlimited;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresUnlimitedMixin {
    @Shadow private static boolean enemy(LivingEntity caster,LivingEntity target){throw new AssertionError();}

    @WrapOperation(method="startUnlimited",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$trackForm(Map<?,?> states,Object key,Object value,Operation<Object> original,
                                        ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage){
        Object previous=original.call(states,key,value);
        NightmaresUnlimited.started(caster,source,value);
        return previous;
    }

    @WrapOperation(method="tickUnlimited",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms$Unlimited;until:J",opcode=Opcodes.GETFIELD))
    private static long aci$expireForm(@Coerce Object record,Operation<Long> original){
        return NightmaresUnlimited.active(record)?original.call(record):Long.MIN_VALUE;
    }

    @WrapOperation(method="tickUnlimited",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms;foes(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$anchoredPulse(ServerLevel level,LivingEntity caster,double range,Operation<List<LivingEntity>> original){
        if(!NightmaresUnlimited.restricts(caster))return original.call(level,caster,range);
        var foe=NightmaresUnlimited.candidate(caster,range);
        return foe!=null&&enemy(caster,foe)?List.of(foe):List.of();
    }

    @WrapOperation(method="tickStrikes",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms;strike(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakeElement;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/LivingEntity;FF)V"))
    private static void aci$guardUnlimited(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,
                                            LivingEntity target,float damage,float strength,Operation<Void> strike){
        if(!NightmaresUnlimited.tracked(source)){
            strike.call(level,caster,element,source,target,damage,strength);return;
        }
        if(!NightmaresUnlimited.allows(source,target)||!enemy(caster,target))return;
        float before=target.getHealth();double spirit=NightmaresLances.spiritual(target);
        strike.call(level,caster,element,source,target,damage,strength);
        NightmaresUnlimited.outcome(source,target,before,spirit);
    }
}
