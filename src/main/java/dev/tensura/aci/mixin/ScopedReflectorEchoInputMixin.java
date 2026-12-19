package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ReflectorEchoRoutes;
import dev.tensura.aci.ScopedCutShots;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.ReflectorSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ReflectorSkill.class,remap=false)
abstract class ScopedReflectorEchoInputMixin implements ReflectorEchoRoutes.Hook {
    // CONFIG is static. The instance capability advertises only that the exact digest-gated hooks are woven.
    @Shadow @Final private static UniqueSkillConfig.Reflector CONFIG;
    @Override public UniqueSkillConfig.Reflector aci$reflectorConfig(){return CONFIG;}

    @WrapMethod(method="onTakenDamage")
    private boolean aci$trackRealNativeWound(ManasSkillInstance i,LivingEntity actor,LivingEntity attacker,
            DamageSource source,Changeable<Float> amount,Operation<Boolean> stock){
        Float observed=amount.get();
        return ReflectorEchoRoutes.incoming(actor,i,source,observed==null?0F:observed,
            ()->stock.call(i,actor,attacker,source,amount));
    }
    @WrapMethod(method="onPressed")
    private void aci$ownedNativeEcho(ManasSkillInstance i,LivingEntity actor,int key,int mode,Operation<Void> stock){
        if(ScopedCutShots.echoPress(actor,i,key,mode))stock.call(i,actor,key,mode);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$exactOwnedEchoBody(Level world,Entity entity,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity actor,int key,int mode){
        return ScopedCutShots.echoInsert(world,entity,actor,i,key,mode,()->stock.call(world,entity));
    }
}
