package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedLiquidizePillar;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.LiquidizeMagic;
import io.github.manasmods.tensura.entity.magic.spike.PillarEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=LiquidizeMagic.class,remap=false)
abstract class ScopedLiquidizePillarMixin implements ScopedLiquidizePillar.Woven {
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$native250MP(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedLiquidizePillar.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;Lnet/minecraft/world/entity/LivingEntity;DDZ)Lnet/minecraft/world/entity/Entity;"))
    private <T extends Entity>T aci$originalPillar(Class<T> type,LivingEntity a,double reach,double margin,boolean piercing,Operation<T> stock){
        return ScopedLiquidizePillar.target(type,a,reach,margin,piercing,()->stock.call(type,a,reach,margin,piercing));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity>List<T> aci$oneNativePillar(Level world,Class<T> type,AABB area,Predicate<? super T> nativeCheck,Operation<List<T>> stock){
        return ScopedLiquidizePillar.roster(world,type,area,nativeCheck,p->stock.call(world,type,area,p));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/spike/PillarEntity;setRemoveIn(I)V"))
    private void aci$nativeShortening(PillarEntity p,int t,Operation<Void> stock){ScopedLiquidizePillar.shorten(p,t,()->stock.call(p,t));}
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/magic/aspectual/earth/LiquidizeMagic;liquidizeBlocks(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/BlockHitResult;I)V"))
    private void aci$leaveTerrainBranchStockOnly(LiquidizeMagic spell,ManasSkillInstance i,LivingEntity a,Level w,BlockHitResult hit,int mode,Operation<Void> stock){
        if(ScopedLiquidizePillar.stockTerrain(a))stock.call(spell,i,a,w,hit,mode);
    }
}
