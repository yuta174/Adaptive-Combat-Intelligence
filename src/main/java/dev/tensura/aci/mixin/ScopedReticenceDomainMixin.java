package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedCommandment;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.commandment.ReticenceDomain",remap=false)
abstract class ScopedReticenceDomainMixin{
    @WrapOperation(method="silence",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$bindRealSilenceField(List<?> records,Object entry,Operation<Boolean> original,LivingEntity actor){
        return ScopedCommandment.storeSilence(actor,records,entry,()->original.call(records,entry));
    }
    @ModifyExpressionValue(method="silenced",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
    private static Object aci$whichNativeField(Object field,@Share("aciReticenceField") LocalRef<Object> exact){
        exact.set(field);return field;
    }
    @WrapOperation(method="silenced",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/commandment/ReticenceDomain;requiresCasting(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1)
    private static boolean aci$ownedFieldOnlyAffectsOriginal(ManasSkillInstance i,LivingEntity actor,Operation<Boolean> original,
            @Share("aciReticenceField") LocalRef<Object> field){
        return ScopedCommandment.scanSilence(field.get(),i,actor,()->original.call(i,actor));
    }
}
