package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.HeatWavePress;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.HeatSphereProjectile;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=HeatSphereProjectile.class,remap=false)
abstract class ScopedHeatSphereMixin extends TensuraFlyingProjectile implements HeatWavePress.Carrier {
    @Unique private HeatWavePress.Mark aci$heat;
    @Unique private boolean aci$orphanHeat;
    @Unique private static final String ACI_HEAT_TOMBSTONE="tensura_aci:scoped_heat_wave";
    ScopedHeatSphereMixin(EntityType<? extends Projectile> type,Level level){super(type,level);}
    @Override public HeatWavePress.Mark aci$heatMark(){return aci$heat;}
    @Override public void aci$heatMark(HeatWavePress.Mark mark){if(aci$heat==null)aci$heat=mark;}
    @Override public boolean aci$heatOrphan(){return aci$orphanHeat;}
    @Override public boolean shouldBeSaved(){return !HeatWavePress.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !HeatWavePress.marked(this)&&super.saveAsPassenger(tag);}
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);if(HeatWavePress.marked(this))tag.putBoolean(ACI_HEAT_TOMBSTONE,true);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);if(tag.getBoolean(ACI_HEAT_TOMBSTONE))aci$orphanHeat=true;
    }
    @WrapMethod(method="tick")
    private void aci$scopeTick(Operation<Void> original){
        HeatWavePress.tick((HeatSphereProjectile)(Object)this,()->original.call());
    }
    @WrapOperation(method="applyEffectAround",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$onlyCommittedTarget(Level level,Class<T> type,AABB bounds,Predicate<? super T> nativeTest,Operation<List<T>> original){
        return HeatWavePress.marked(this)?HeatWavePress.recipients((HeatSphereProjectile)(Object)this,type,bounds,nativeTest)
            :original.call(level,type,bounds,nativeTest);
    }
    @WrapOperation(method="applyEffectAround",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/projectile/magic/HeatSphereProjectile;dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z"))
    private boolean aci$originalHeatDamage(HeatSphereProjectile shot,Entity target,float amount,float costing,Operation<Boolean> original){
        return HeatWavePress.aura(shot,target,()->original.call(shot,target,amount,costing));
    }
}
