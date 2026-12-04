package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresBlades;
import dev.tensura.aci.NightmaresGeysers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresBladesMixin {
    @WrapOperation(method="startBlades",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$observeBlades(Map<?,?> states,Object key,Object value,Operation<Object> original,
                                            ServerLevel level,LivingEntity caster,MakeElement element,float damage){
        Object previous=original.call(states,key,value);
        NightmaresBlades.observeStart(caster,value);
        return previous;
    }

    @WrapOperation(method="bladeBonus",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$guardBladeBonus(Map<?,?> states,Object key,Operation<Object> original,
                                             LivingEntity victim,DamageSource cause){
        Object state=original.call(states,key);
        return state==null||NightmaresBlades.allowBonus(state,victim,cause)?state:null;
    }
}
