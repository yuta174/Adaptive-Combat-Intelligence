package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GnomeEarthSpikes;
import io.github.manasmods.tensura.entity.magic.spike.MagicSpikeEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=MagicSpikeEntity.class,remap=false)
abstract class GnomeEarthSpikesExtendMixin {
    @WrapOperation(method="doExtendingEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> aci$scopedExtension(Level l,Entity e,AABB a,Predicate<? super Entity> p,Operation<List<Entity>> op){
        var e0=(Entity)(Object)this;
        return dev.tensura.aci.ScopedCoreSpikes.filter(e0,dev.tensura.aci.ScopedFireWalls.filter(e0,GnomeEarthSpikes.occupants((MagicSpikeEntity)(Object)this,op.call(l,e,a,p))));
    }
}
