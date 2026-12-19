package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.SpiritStagSolarWave;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.SolarGrenadeProjectile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SolarGrenadeProjectile.class,remap=false)
abstract class SpiritStagWaveImpactMixin extends TensuraFlyingProjectile {
    SpiritStagWaveImpactMixin(EntityType<? extends Projectile> type,Level l){super(type,l);}
    @Override public boolean shouldBeSaved(){return !SpiritStagSolarWave.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !SpiritStagSolarWave.marked(this)&&super.saveAsPassenger(tag);}
    @WrapMethod(method="onExplosion")
    private void aci$scopedSplash(double x,double y,double z,Operation<Void> original){
        if(SpiritStagSolarWave.splash(this))original.call(x,y,z);
    }
    @ModifyExpressionValue(method="onExplosion",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<?> aci$oneFoe(List<?> original){return SpiritStagSolarWave.onlyOriginal(this,original);}
}
