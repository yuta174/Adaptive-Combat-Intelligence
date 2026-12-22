package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCoreRadial;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedCoreRadial.PREFIX+"aspectual.illusion.ConfusionMagic",ScopedCoreRadial.PREFIX+"spiritual.darkness.DarknessMagic"},remap=false)
public abstract class ScopedCoreRadialConfusionMixin implements ScopedCoreRadial.DarkEffect {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$confuse(LivingEntity t,MobEffectInstance e,Entity source,Operation<Boolean> stock,
                                ManasSkillInstance known,LivingEntity a,int key,int mode,int held){
        return ScopedCoreRadial.effect(t,e,a,()->stock.call(t,e,source));
    }
}
