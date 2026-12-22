package dev.tensura.aci.mixin;
import dev.tensura.aci.NightmareSpatialInput;
import dev.tensura.aci.NightmareStatePress;
import com.github.hvnbael.trnightmare.entity.merlin.MerlinProjectionEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
final class NightmareSpatialPressMixins {
    @Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.skill.ultimate.WorldMapSkill",
        "com.github.hvnbael.trnightmare.ability.magic.merlin.MassTeleportationMagic",
        "com.github.hvnbael.trnightmare.ability.magic.merlin.ProjectionMagic"},remap=false)
    abstract static class Entry implements NightmareStatePress.Woven{
        @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$originalSpatialInput(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
            if(!NightmareStatePress.enter(this,i,a,key,mode))cb.cancel();
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.merlin.MassTeleportationMagic",remap=false)
    abstract static class Mass {
        @ModifyExpressionValue(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isShiftKeyDown()Z"),require=1)
        private boolean aci$markInput(boolean stock,@Local(argsOnly=true) LivingEntity a){return NightmareStatePress.markInput(stock,a);}
        @ModifyExpressionValue(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
        private List<LivingEntity> aci$noPassengers(List<LivingEntity> stock,@Local(argsOnly=true) LivingEntity a){
            return NightmareStatePress.spatialFoe(NightmareStatePress.MASS,a)==null?stock:List.of();
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.entity.merlin.MerlinProjectionEntity",remap=false)
    abstract static class Body {
        @Unique private UUID aci$originalFoe;
        // project() calls lure() synchronously on its own new, unsaved body; later lures retain the same permitted foe.
        @ModifyExpressionValue(method="lure",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private List<Mob> aci$nativeDecoyList(List<Mob> stock){
            var self=(MerlinProjectionEntity)(Object)this;
            if(aci$originalFoe==null)aci$originalFoe=NightmareSpatialInput.bindProjection(self);
            return NightmareSpatialInput.lure(stock,self,aci$originalFoe);
        }
    }
}
