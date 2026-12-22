package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGraceZones;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

final class ScopedGraceZoneInputMixins {
    @Pseudo @Mixin(targets=ScopedGraceZones.TOR,remap=false)
    abstract static class Tornado implements ScopedGraceZones.Input {
        @WrapMethod(method="onPressed")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int s,int mode,Operation<Void> stock){
            if(ScopedGraceZones.enter(ScopedGraceZones.CRESCENT,i,a,s,mode,0))stock.call(i,a,s,mode);
        }
    }
    @Pseudo @Mixin(targets=ScopedGraceZones.SUN,remap=false)
    abstract static class Sunshine implements ScopedGraceZones.Input {
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int held,int s,int mode,Operation<Void> stock){
            if(ScopedGraceZones.enter(ScopedGraceZones.HELIOS,i,a,s,mode,held))stock.call(i,a,held,s,mode);
        }
    }
    @Pseudo @Mixin(targets=ScopedGraceZones.OCEAN_SKILL,remap=false)
    abstract static class Ocean implements ScopedGraceZones.Input {
        @WrapMethod(method="onPressed")
        private void aci$waterPress(ManasSkillInstance i,LivingEntity a,int s,int mode,Operation<Void> stock){
            if(ScopedGraceZones.enter(ScopedGraceZones.OCEAN,i,a,s,mode,0))stock.call(i,a,s,mode);
        }
    }
    @Pseudo @Mixin(targets=ScopedGraceZones.ZONES,remap=false)
    abstract static class Queue {
        @WrapOperation(method="add",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
        private static boolean aci$pending(List<?> q,Object body,Operation<Boolean> stock){
            return ScopedGraceZones.enqueue(body,()->stock.call(q,body));
        }
    }
    @Pseudo @Mixin(targets=ScopedGraceZones.ZONES+"$Zone",remap=false)
    abstract static class Mark implements ScopedGraceZones.Mark {
        @Unique private Object aci$graceLease;
        public Object aci$graceTag(){return aci$graceLease;}
        public void aci$graceTag(Object x){aci$graceLease=x;}
    }
}
