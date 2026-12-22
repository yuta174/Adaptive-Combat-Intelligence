package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedCrushingGravity;
import dev.tensura.aci.ScopedCrushingGravity.Body;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCrushingGravity.GRAVITY+"$Domain",remap=false)
abstract class ScopedCrushingDomainRecordMixin implements Body {
    @Unique private GrimoireBursts.Frame aci$gravityDomain;
    @Accessor("level") public abstract ServerLevel aci$world();
    @Accessor("caster") public abstract LivingEntity aci$actor();
    @Accessor("source") public abstract DamageSource aci$source();
    @Accessor("damage") public abstract float aci$raw();
    @Accessor("until") public abstract long aci$end();
    public GrimoireBursts.Frame aci$scope(){return aci$gravityDomain;}
    public void aci$scope(GrimoireBursts.Frame f){aci$gravityDomain=f;}
}
