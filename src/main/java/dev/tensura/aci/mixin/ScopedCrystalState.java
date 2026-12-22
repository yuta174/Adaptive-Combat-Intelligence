package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.CRYSTAL+"CrystalMagic",remap=false)
public interface ScopedCrystalState {
    @Accessor("STORMS") static List<?> aci$storms(){throw new AssertionError();}
    @Invoker("along") static List<LivingEntity> aci$along(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,LivingEntity except){throw new AssertionError();}
}
