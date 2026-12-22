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

@Pseudo @Mixin(targets={ScopedCoreRadial.PREFIX+"spiritual.wind.AerialBladeMagic",
    ScopedCoreRadial.PREFIX+"spiritual.light.SolarFlareMagic",ScopedCoreRadial.PREFIX+"aspectual.illusion.ConfusionMagic",ScopedCoreRadial.PREFIX+"spiritual.darkness.DarknessMagic"},remap=false)
public abstract class ScopedCoreRadialMixin implements ScopedCoreRadial.DarkRelease {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedCoreRadial.debit(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <E extends Entity> List<E> aci$targets(Level l,Class<E> type,AABB box,Predicate<? super E> mayHit,Operation<List<E>> stock,
                                                   ManasSkillInstance known,LivingEntity a,int key,int mode,int held){
        return ScopedCoreRadial.targets(l,box,a,()->stock.call(l,type,box,mayHit));
    }
}
