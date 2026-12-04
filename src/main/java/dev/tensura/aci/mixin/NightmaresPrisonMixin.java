package dev.tensura.aci.mixin;

import java.util.List;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresGeysers;
import dev.tensura.aci.NightmaresPrisons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresPrisonMixin {
    private static final String RECORD="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms$Prison;";

    @WrapOperation(method="startPrison",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms;aimed(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$verifyAim(ServerLevel level,LivingEntity caster,double range,Operation<LivingEntity> original){
        return NightmaresPrisons.aim(caster,original.call(level,caster,range));
    }

    @WrapOperation(method="startPrison",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$trackPrison(List<?> prisons,Object record,Operation<Boolean> original,
                                           ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage){
        boolean added=original.call(prisons,record);
        if(added)NightmaresPrisons.started(caster,record);
        return added;
    }

    @WrapOperation(method="tickPrisons",at=@At(value="INVOKE",target=RECORD+"until()J"))
    private static long aci$expireStale(@Coerce Object prison,Operation<Long> original){
        return NightmaresPrisons.active(prison)?original.call(prison):Long.MIN_VALUE;
    }

    @WrapOperation(method="prisoned",at=@At(value="INVOKE",target=RECORD+"target()Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$hideStale(@Coerce Object prison,Operation<LivingEntity> original){
        return NightmaresPrisons.active(prison)?original.call(prison):null;
    }
}
