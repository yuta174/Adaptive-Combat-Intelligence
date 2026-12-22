package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.StagnatorPulse;
import io.github.manasmods.manascore.skill.api.*;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.StagnatorSkill",remap=false)
abstract class StagnatorPulseMixin implements StagnatorPulse.Scoped {
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return StagnatorPulse.payment(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="stagnateAura",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$select(Level l,Class<LivingEntity> kind,AABB bounds,Predicate<LivingEntity> predicate,Operation<List<LivingEntity>> original,ManasSkillInstance i,LivingEntity actor,int duration,int mode){
        return StagnatorPulse.scope(l,actor,original.call(l,kind,bounds,predicate));
    }
    @WrapOperation(method="stagnateAura",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$apply(LivingEntity t,MobEffectInstance effect,Entity source,ManasSkill skill,int mode,Operation<Boolean> original){
        return StagnatorPulse.allowed(t,source)&&original.call(t,effect,source,skill,mode);
    }
}
