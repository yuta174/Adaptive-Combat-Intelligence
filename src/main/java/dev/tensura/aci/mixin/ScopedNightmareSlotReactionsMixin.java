package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedNightmareSlotReactions;
import dev.tensura.aci.ScopedArcaneHolyHit;
import dev.tensura.aci.ScopedMultidimensionalBarrier;
import dev.tensura.aci.ScopedVirtuosoCancel;
import static dev.tensura.aci.ScopedNightmareSlotReactions.Phase.*;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedNightmareSlotReactionsMixin {
    @WrapMethod(method="onBeingDamaged")
    private boolean aci$nativeNightmareGuard(LivingEntity a,DamageSource d,float v,Operation<Boolean> stock){
        var i=(ManasSkillInstance)(Object)this;
        return ScopedNightmareSlotReactions.apply(BEFORE,i,a,null,d,v,
            ()->ScopedVirtuosoCancel.before(i,a,d,v,()->stock.call(a,d,v)));
    }
    @WrapMethod(method="onDamageEntity")
    private boolean aci$nativeNightmareHit(LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> v,Operation<Boolean> stock){
        var i=(ManasSkillInstance)(Object)this;
        if(ScopedArcaneHolyHit.childEvent(a,t,d))return stock.call(a,t,d,v);
        return ScopedNightmareSlotReactions.apply(HIT,i,a,t,d,v==null?null:v.get(),
            ()->ScopedArcaneHolyHit.reaction(i,a,t,d,v==null?null:v.get(),()->stock.call(a,t,d,v)));
    }
    @WrapMethod(method="onTakenDamage")
    private boolean aci$nativeNightmareTaken(LivingEntity a,DamageSource d,Changeable<Float> v,Operation<Boolean> stock){
        var i=(ManasSkillInstance)(Object)this;
        return ScopedMultidimensionalBarrier.react(i,a,d,v,()->ScopedNightmareSlotReactions.apply(TAKEN,i,a,null,d,v==null?null:v.get(),()->stock.call(a,d,v)));
    }
}
