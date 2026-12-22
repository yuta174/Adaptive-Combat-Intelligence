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

@Pseudo @Mixin(targets=ScopedCrushingGravity.GRAVITY,remap=false)
public interface ScopedCrushingDomainAccess {
    @Accessor("DOMAINS") static Map<UUID,Object> aci$domains(){throw new AssertionError();}
    @Accessor("PINNED") static Map<UUID,LivingEntity> aci$nativePins(){throw new AssertionError();}
}
