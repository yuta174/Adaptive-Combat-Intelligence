package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FolgenSpearhead;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.SpearheadSkill;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=SpearheadSkill.class,remap=false)
abstract class FolgenSpearheadMixin {
    @WrapOperation(method="onTick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$qualifiedCohort(Level l,Class<LivingEntity> kind,AABB area,Predicate<LivingEntity> p,
            Operation<List<LivingEntity>> stock,ManasSkillInstance learned,LivingEntity actor) {
        return FolgenSpearhead.allies(l,kind,area,p,learned,actor,()->stock.call(l,kind,area,p));
    }

    @WrapOperation(method="onTick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$recheckRecipient(LivingEntity k,MobEffectInstance effect,Entity source,Operation<Boolean> stock) {
        return FolgenSpearhead.apply(k,effect,source,()->stock.call(k,effect,source));
    }
}
