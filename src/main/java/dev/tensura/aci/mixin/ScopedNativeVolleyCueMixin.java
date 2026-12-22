package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeLightVolley;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Projectile.class)
abstract class ScopedNativeVolleyCueMixin{
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/projectile/Projectile;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/Entity;)V"),require=1)
    private void aci$noScopedVolleyWorldShootCue(Projectile p,Holder<GameEvent> cue,Entity source,Operation<Void> original){
        if(!dev.tensura.aci.ScopedTuskNails.marked(p)&&!dev.tensura.aci.ScopedPrismaticFracture.marked(p)&&!dev.tensura.aci.ScopedNativeAuraVolleys.marked(p)&&!dev.tensura.aci.ScopedWindTornado.marked(p)&&!ScopedNativeLightVolley.marked(p)&&!dev.tensura.aci.DemonChannels.gokMarked(p))original.call(p,cue,source);
    }
}
