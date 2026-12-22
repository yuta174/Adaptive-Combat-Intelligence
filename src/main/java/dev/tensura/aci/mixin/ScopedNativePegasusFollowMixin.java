package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.ai.behaviour.path.SubordinateFollowOwner",remap=false)
abstract class ScopedNativePegasusFollowMixin {
    @Inject(method="teleportToTarget(Lnet/minecraft/world/entity/PathfinderMob;Lnet/minecraft/world/entity/LivingEntity;)V",
        at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noRemoteFollow(PathfinderMob self,LivingEntity target,CallbackInfo cb){
        if(ScopedNativeSummons.marked(self))cb.cancel();
    }
}
