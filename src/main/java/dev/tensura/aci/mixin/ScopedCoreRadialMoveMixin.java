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

@Pseudo @Mixin(targets=ScopedCoreRadial.PREFIX+"spiritual.wind.AerialBladeMagic",remap=false)
public abstract class ScopedCoreRadialMoveMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$movement(LivingEntity t,Vec3 v,Operation<Void> stock,
                              ManasSkillInstance known,LivingEntity a,int key,int mode,int held){
        if(ScopedCoreRadial.move(t,v,a))stock.call(t,v);
    }
}
