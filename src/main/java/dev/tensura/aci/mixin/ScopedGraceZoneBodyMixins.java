package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGraceZones;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

final class ScopedGraceZoneBodyMixins {
    @Pseudo @Mixin(targets={ScopedGraceZones.ZONES+"$Crescent",ScopedGraceZones.ZONES+"$FistTorrent"},remap=false)
    abstract static class Tick {
        @WrapMethod(method="tick")
        private boolean aci$tick(long now,Operation<Boolean> stock){
            return ScopedGraceZones.tick(this,now,()->stock.call(now));
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$target(ServerLevel w,Class<T> c,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedGraceZones.targets(this,w,c,box,p,x->stock.call(w,c,box,x));
        }
    }
    @Pseudo @Mixin(targets=ScopedGraceZones.ZONES+"$Crescent",remap=false)
    abstract static class Terrain {
        @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/world/TensuraGameRules;canSkillGrief(Lnet/minecraft/world/level/Level;)Z"))
        private boolean aci$noEdits(Level w,Operation<Boolean> stock){return ScopedGraceZones.terrain(this)&&stock.call(w);}
        @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$noDestroy(ServerLevel w,BlockPos at,boolean drop,Entity actor,Operation<Boolean> stock){
            return ScopedGraceZones.terrain(this)&&stock.call(w,at,drop,actor);
        }
    }
    @Pseudo @Mixin(targets=ScopedGraceZones.ZONES+"$FistTorrent",remap=false)
    abstract static class Helios {
        @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"))
        private void aci$onlyIgniteOriginal(LivingEntity t,float duration,Operation<Void> stock){
            if(ScopedGraceZones.ignite(this,t,duration))stock.call(t,duration);
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$onlyPushOriginal(LivingEntity t,Vec3 d,Operation<Void> stock){
            if(ScopedGraceZones.push(this,t,d))stock.call(t,d);
        }
        @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
        private void aci$markOriginal(LivingEntity t,boolean b,Operation<Void> stock){
            if(ScopedGraceZones.mark(this,t))stock.call(t,b);
        }
    }
}
