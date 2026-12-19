package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import dev.tensura.aci.GrimoireBursts;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

public final class ScopedElementalDragonLightningRecords {
    @Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic$Body",remap=false)
    public abstract static class Body implements GrimoireBursts.LightningDragonOccupant {
        @Shadow @Final DragonSlayerKit.Striker striker;
        public DragonSlayerKit.Striker aci$lightStriker(){return striker;}
    }
    @Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic$Spear",remap=false)
    public abstract static class Spear implements GrimoireBursts.LightningSpear {
        @Unique private GrimoireBursts.Frame aci$scope;
        @Shadow @Final DragonSlayerKit.Striker striker;
        @Shadow @Final ServerLevel level;
        @Shadow Vec3 pos;
        @Shadow @Final Vec3 dir;
        @Shadow double traveled;
        @Shadow @Final Set<Integer> hit;
        public GrimoireBursts.Frame aci$lightScope(){return aci$scope;}
        public void aci$lightScope(GrimoireBursts.Frame f){aci$scope=f;}
        public DragonSlayerKit.Striker aci$lightStriker(){return striker;}
        public ServerLevel aci$lightWorld(){return level;}
        public Vec3 aci$lightPos(){return pos;}
        public Vec3 aci$lightDir(){return dir;}
        public double aci$lightTravel(){return traveled;}
        public Set<Integer> aci$nativeHits(){return hit;}
    }
    @Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic$Dome",remap=false)
    public abstract static class Dome implements GrimoireBursts.LightningDome {
        @Unique private GrimoireBursts.Frame aci$scope;
        @Shadow @Final DragonSlayerKit.Striker striker;
        @Shadow @Final ServerLevel level;
        @Shadow @Final Vec3 point;
        @Shadow @Final long at;
        @Shadow @Final LivingEntity center;
        public GrimoireBursts.Frame aci$lightScope(){return aci$scope;}
        public void aci$lightScope(GrimoireBursts.Frame f){aci$scope=f;}
        public DragonSlayerKit.Striker aci$lightStriker(){return striker;}
        public ServerLevel aci$lightWorld(){return level;}
        public Vec3 aci$nativePoint(){return point;}
        public LivingEntity aci$nativeCenter(){return center;}
        public long aci$nativeDue(){return at;}
    }
    private ScopedElementalDragonLightningRecords(){}
}
